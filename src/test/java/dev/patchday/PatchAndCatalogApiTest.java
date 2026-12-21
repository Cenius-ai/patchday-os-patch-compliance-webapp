package dev.patchday;

import io.micronaut.http.HttpStatus;
import io.micronaut.context.annotation.Property;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Errata catalogue, the patch assignment lifecycle and maintenance windows. */
@MicronautTest
@Property(name = "micronaut.server.port", value = "-1")
@Property(name = "datasources.default.url", value = "jdbc:h2:mem:patchdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PatchAndCatalogApiTest extends ApiTestSupport {

    private long groupId(String cookie, String slug) {
        return getList("/api/host-groups", cookie).list().stream()
                .map(ApiTestSupport::asMap)
                .filter(group -> slug.equals(group.get("slug")))
                .map(group -> ((Number) group.get("id")).longValue())
                .findFirst()
                .orElseThrow();
    }

    private long createHost(String cookie, String hostname, long groupId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("hostname", hostname);
        payload.put("osFamily", "UBUNTU");
        payload.put("osVersion", "24.04 LTS");
        payload.put("environment", "STAGING");
        payload.put("hostGroupId", groupId);
        Result created = post("/api/hosts", payload, cookie);
        assertEquals(HttpStatus.CREATED.getCode(), created.status(), "host fixture must be creatable");
        return ((Number) created.map().get("id")).longValue();
    }

    private int groupPercent(String cookie, long groupId) {
        List<?> groups = (List<?>) getMap("/api/compliance/groups", cookie).map().get("groups");
        return groups.stream()
                .map(ApiTestSupport::asMap)
                .filter(group -> ((Number) group.get("groupId")).longValue() == groupId)
                .map(group -> ((Number) group.get("compliancePercent")).intValue())
                .findFirst()
                .orElseThrow();
    }

    @Test
    void errataAreGroupedBySeverityWithAffectedHostCounts() {
        String cookie = sessionCookie();

        Result all = getList("/api/errata", cookie);
        assertEquals(14, all.list().size());
        for (Object row : all.list()) {
            Map<String, Object> erratum = asMap(row);
            assertNotNull(erratum.get("advisoryId"));
            assertNotNull(erratum.get("synopsis"));
            assertNotNull(erratum.get("patchType"));
            assertNotNull(erratum.get("issuedAt"));
            assertTrue(erratum.containsKey("affectedHostCount"));
        }

        Result critical = getList("/api/errata?severity=CRITICAL", cookie);
        assertEquals(4, critical.list().size());
        for (Object row : critical.list()) {
            assertEquals("CRITICAL", asMap(row).get("severity"));
        }

        Result allFour = getList("/api/errata", cookie);
        long distinctSeverities = allFour.list().stream()
                .map(ApiTestSupport::asMap)
                .map(row -> row.get("severity"))
                .distinct()
                .count();
        assertEquals(4, distinctSeverities, "all four severities are represented");
    }

    @Test
    void erratumDetailListsTheAffectedHosts() {
        String cookie = sessionCookie();
        long id = ((Number) asMap(getList("/api/errata", cookie).list().get(0)).get("id")).longValue();

        Result detail = getMap("/api/errata/" + id, cookie);
        assertEquals(HttpStatus.OK.getCode(), detail.status());
        List<?> hosts = (List<?>) detail.map().get("hosts");
        assertNotNull(hosts);
        for (Object row : hosts) {
            assertNotNull(asMap(row).get("hostname"));
            assertNotNull(asMap(row).get("status"));
        }
    }

    @Test
    void duplicateAdvisoryIdIsAConflictAndNewErrataRoundTrip() {
        String cookie = sessionCookie();
        Map<String, Object> payload = new HashMap<>();
        payload.put("advisoryId", "RHSA-2025:1487");
        payload.put("title", "duplicate attempt");
        payload.put("synopsis", "should be rejected");
        payload.put("severity", "CRITICAL");
        payload.put("patchType", "SECURITY");
        payload.put("issuedAt", LocalDate.now().toString());

        Result duplicate = post("/api/errata", payload, cookie);
        assertEquals(HttpStatus.CONFLICT.getCode(), duplicate.status());
        assertTrue(asMap(duplicate.map().get("errors")).containsKey("advisoryId"));

        payload.put("advisoryId", "USN-9999-1");
        payload.put("title", "openssl: regression in renegotiation");
        Result created = post("/api/errata", payload, cookie);
        assertEquals(HttpStatus.CREATED.getCode(), created.status());
        long id = ((Number) created.map().get("id")).longValue();
        assertEquals("USN-9999-1", created.map().get("advisoryId"));

        assertEquals(HttpStatus.NO_CONTENT.getCode(), delete("/api/errata/" + id, cookie).status());
        Result afterDelete = getMap("/api/errata/" + id, cookie);
        assertEquals(HttpStatus.NOT_FOUND.getCode(), afterDelete.status());

        payload.put("advisoryId", "");
        Result invalid = post("/api/errata", payload, cookie);
        assertEquals(HttpStatus.BAD_REQUEST.getCode(), invalid.status());
        assertTrue(asMap(invalid.map().get("errors")).containsKey("advisoryId"));
    }

    @Test
    void assigningAndApplyingAPatchRaisesGroupCompliance() {
        String cookie = sessionCookie();
        long stagingGroup = groupId(cookie, "app-staging");
        long hostId = createHost(cookie, "patch-lifecycle.example.com", stagingGroup);
        long errataId = ((Number) asMap(getList("/api/errata?severity=LOW", cookie).list().get(0)).get("id")).longValue();

        int percentBefore = groupPercent(cookie, stagingGroup);
        assertTrue(percentBefore < 100, "staging starts below full compliance");

        Result assigned = post("/api/hosts/" + hostId + "/patches", Map.of("errataId", errataId), cookie);
        assertEquals(HttpStatus.CREATED.getCode(), assigned.status());
        assertEquals("PENDING", assigned.map().get("status"));
        long assignmentId = ((Number) assigned.map().get("id")).longValue();

        Result hostAfterAssign = getMap("/api/hosts/" + hostId, cookie);
        assertEquals(1, ((Number) hostAfterAssign.map().get("pendingCount")).intValue());

        Result duplicate = post("/api/hosts/" + hostId + "/patches", Map.of("errataId", errataId), cookie);
        assertEquals(HttpStatus.CONFLICT.getCode(), duplicate.status());
        assertTrue(asMap(duplicate.map().get("errors")).containsKey("errataId"));

        int percentAfterAssign = groupPercent(cookie, stagingGroup);
        assertTrue(percentAfterAssign <= percentBefore, "an unapplied patch cannot raise compliance");

        Result applied = patch("/api/patch-assignments/" + assignmentId, Map.of("status", "APPLIED"), cookie);
        assertEquals(HttpStatus.OK.getCode(), applied.status());
        assertEquals("APPLIED", applied.map().get("status"));
        assertNotNull(applied.map().get("appliedAt"));

        int percentAfterApply = groupPercent(cookie, stagingGroup);
        assertTrue(percentAfterApply > percentAfterAssign,
                "marking a patch applied must raise the owning group's compliance");

        Result hostAfterApply = getMap("/api/hosts/" + hostId, cookie);
        assertEquals(0, ((Number) hostAfterApply.map().get("pendingCount")).intValue());
        assertEquals(1, ((Number) hostAfterApply.map().get("appliedCount")).intValue());

        assertEquals(HttpStatus.NO_CONTENT.getCode(),
                delete("/api/patch-assignments/" + assignmentId, cookie).status());
        assertEquals(0, getList("/api/hosts/" + hostId + "/patches", cookie).list().size());

        delete("/api/hosts/" + hostId, cookie);
    }

    @Test
    void maintenanceWindowsValidateTimesAndDeriveState() {
        String cookie = sessionCookie();
        long stagingGroup = groupId(cookie, "app-staging");
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
        LocalDateTime start = LocalDateTime.now().plusDays(20).withHour(22).withMinute(0).withSecond(0).withNano(0);

        Map<String, Object> payload = new HashMap<>();
        payload.put("name", "Windows API test");
        payload.put("hostGroupId", stagingGroup);
        payload.put("startsAt", start.format(formatter));
        payload.put("endsAt", start.minusHours(2).format(formatter));
        payload.put("notes", "end before start must fail");

        Result invalid = post("/api/maintenance-windows", payload, cookie);
        assertEquals(HttpStatus.BAD_REQUEST.getCode(), invalid.status());
        assertTrue(asMap(invalid.map().get("errors")).containsKey("endsAt"));

        payload.put("endsAt", start.plusHours(4).format(formatter));
        Result created = post("/api/maintenance-windows", payload, cookie);
        assertEquals(HttpStatus.CREATED.getCode(), created.status());
        assertEquals("UPCOMING", created.map().get("state"));
        assertEquals("Application – Staging", created.map().get("hostGroupName"));
        long id = ((Number) created.map().get("id")).longValue();

        Result overlaps = getList("/api/maintenance-windows/overlaps?hostGroupId=" + stagingGroup
                + "&startsAt=" + start.plusHours(1).format(formatter)
                + "&endsAt=" + start.plusHours(2).format(formatter), cookie);
        assertTrue(overlaps.list().stream()
                .map(ApiTestSupport::asMap)
                .anyMatch(window -> ((Number) window.get("id")).longValue() == id),
                "the overlap probe must find the window just created");

        Result listed = getList("/api/maintenance-windows", cookie);
        LocalDateTime previous = null;
        for (Object row : listed.list()) {
            LocalDateTime startsAt = LocalDateTime.parse(String.valueOf(asMap(row).get("startsAt")));
            if (previous != null) {
                assertTrue(!startsAt.isBefore(previous), "windows are returned in start order");
            }
            previous = startsAt;
            String state = String.valueOf(asMap(row).get("state"));
            assertTrue(List.of("UPCOMING", "ACTIVE", "COMPLETED").contains(state));
        }

        assertEquals(HttpStatus.NO_CONTENT.getCode(), delete("/api/maintenance-windows/" + id, cookie).status());
        assertTrue(getList("/api/maintenance-windows", cookie).list().stream()
                .map(ApiTestSupport::asMap)
                .noneMatch(window -> ((Number) window.get("id")).longValue() == id), "window is gone");
    }

    @Test
    void hostDetailPatchListIsNewestFirst() {
        String cookie = sessionCookie();
        Result patches = getList("/api/hosts/1/patches", cookie);
        assertEquals(HttpStatus.OK.getCode(), patches.status());
        assertNotEquals(0, patches.list().size(), "the seeded host carries patch assignments");

        String previous = null;
        for (Object row : patches.list()) {
            String assignedAt = String.valueOf(asMap(row).get("assignedAt"));
            if (previous != null) {
                assertTrue(assignedAt.compareTo(previous) <= 0, "assignments are newest first");
            }
            previous = assignedAt;
        }
    }
}
