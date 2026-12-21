package dev.patchday;

import io.micronaut.http.HttpStatus;
import io.micronaut.context.annotation.Property;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Host inventory, host groups, compliance aggregation and the dashboard summary. */
@MicronautTest
@Property(name = "micronaut.server.port", value = "-1")
@Property(name = "datasources.default.url", value = "jdbc:h2:mem:inventorydb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InventoryApiTest extends ApiTestSupport {

    @Test
    void seededHostsCarryOperatingSystemGroupAndPendingCounts() {
        String cookie = sessionCookie();
        Result result = getList("/api/hosts", cookie);

        assertEquals(HttpStatus.OK.getCode(), result.status());
        assertEquals(18, result.list().size(), "the seeder loads eighteen hosts");

        Map<String, Object> first = asMap(result.list().get(0));
        assertNotNull(first.get("hostname"));
        assertNotNull(first.get("osFamily"));
        assertNotNull(first.get("osVersion"));
        assertNotNull(first.get("hostGroupName"));
        assertTrue(first.containsKey("pendingCount"));
        assertTrue(first.containsKey("appliedCount"));
    }

    @Test
    void hostSearchAndGroupFilterNarrowTheList() {
        String cookie = sessionCookie();
        Result byName = getList("/api/hosts?q=web0", cookie);
        assertEquals(5, byName.list().size(), "web01..web05 exist");
        for (Object row : byName.list()) {
            assertTrue(String.valueOf(asMap(row).get("hostname")).startsWith("web0"));
        }

        Result groups = getList("/api/host-groups", cookie);
        long databaseGroupId = groups.list().stream()
                .map(ApiTestSupport::asMap)
                .filter(group -> "db-tier-prod".equals(group.get("slug")))
                .map(group -> ((Number) group.get("id")).longValue())
                .findFirst()
                .orElseThrow();
        Result byGroup = getList("/api/hosts?groupId=" + databaseGroupId, cookie);
        assertEquals(3, byGroup.list().size());
    }

    @Test
    void createUpdateAndDeleteAHost() {
        String cookie = sessionCookie();
        Result groups = getList("/api/host-groups", cookie);
        long groupId = ((Number) asMap(groups.list().get(0)).get("id")).longValue();

        Map<String, Object> payload = new HashMap<>();
        payload.put("hostname", "api-test-01.example.com");
        payload.put("osFamily", "RHEL");
        payload.put("osVersion", "9.4");
        payload.put("environment", "STAGING");
        payload.put("hostGroupId", groupId);

        Result created = post("/api/hosts", payload, cookie);
        assertEquals(HttpStatus.CREATED.getCode(), created.status());
        long id = ((Number) created.map().get("id")).longValue();
        assertEquals("api-test-01.example.com", created.map().get("hostname"));

        Result listed = getList("/api/hosts", cookie);
        assertTrue(listed.list().size() == 19, "the new host is listed");

        payload.put("osVersion", "9.5");
        Result updated = put("/api/hosts/" + id, payload, cookie);
        assertEquals(HttpStatus.OK.getCode(), updated.status());
        assertEquals("9.5", updated.map().get("osVersion"));

        Result deleted = delete("/api/hosts/" + id, cookie);
        assertEquals(HttpStatus.NO_CONTENT.getCode(), deleted.status());
        assertEquals(18, getList("/api/hosts", cookie).list().size());
    }

    @Test
    void blankAndDuplicateHostnamesAreRejectedWithFieldErrors() {
        String cookie = sessionCookie();
        Result groups = getList("/api/host-groups", cookie);
        long groupId = ((Number) asMap(groups.list().get(0)).get("id")).longValue();

        Map<String, Object> blank = new HashMap<>();
        blank.put("hostname", "   ");
        blank.put("osFamily", "RHEL");
        blank.put("osVersion", "9.4");
        blank.put("environment", "PRODUCTION");
        blank.put("hostGroupId", groupId);

        Result blankResult = post("/api/hosts", blank, cookie);
        assertEquals(HttpStatus.BAD_REQUEST.getCode(), blankResult.status());
        assertTrue(asMap(blankResult.map().get("errors")).containsKey("hostname"));

        blank.put("hostname", "db01.prod.example.com");
        Result duplicate = post("/api/hosts", blank, cookie);
        assertEquals(HttpStatus.CONFLICT.getCode(), duplicate.status());
        assertTrue(asMap(duplicate.map().get("errors")).containsKey("hostname"));

        blank.put("hostname", "unknown-group.example.com");
        blank.put("hostGroupId", 99999);
        Result unknownGroup = post("/api/hosts", blank, cookie);
        assertEquals(HttpStatus.BAD_REQUEST.getCode(), unknownGroup.status());
        assertTrue(asMap(unknownGroup.map().get("errors")).containsKey("hostGroupId"));
    }

    @Test
    void unknownHostIs404() {
        Result result = getMap("/api/hosts/999999", sessionCookie());
        assertEquals(HttpStatus.NOT_FOUND.getCode(), result.status());
    }

    @Test
    void complianceIsAppliedOverTotalPerGroupAndFleetWide() {
        String cookie = sessionCookie();
        Result result = getMap("/api/compliance/groups", cookie);

        assertEquals(HttpStatus.OK.getCode(), result.status());
        List<?> groups = (List<?>) result.map().get("groups");
        assertEquals(4, groups.size());

        long total = 0;
        long applied = 0;
        for (Object row : groups) {
            Map<String, Object> group = asMap(row);
            long groupTotal = ((Number) group.get("totalAssignments")).longValue();
            long groupApplied = ((Number) group.get("appliedAssignments")).longValue();
            int percent = ((Number) group.get("compliancePercent")).intValue();
            assertTrue(percent >= 0 && percent <= 100, "percent must be a percentage");
            assertEquals(Math.round(100.0 * groupApplied / groupTotal), percent,
                    "percent must equal applied over total for " + group.get("name"));
            total += groupTotal;
            applied += groupApplied;
        }
        assertEquals(72, total, "seventy-two seeded patch assignments");
        assertEquals(Math.round(100.0 * applied / total),
                ((Number) result.map().get("fleetPercent")).intValue());
    }

    @Test
    void groupCrudRejectsDuplicateNamesAndNonEmptyDeletes() {
        String cookie = sessionCookie();

        Result created = post("/api/host-groups",
                Map.of("name", "Edge – Production", "description", "Edge nodes"), cookie);
        assertEquals(HttpStatus.CREATED.getCode(), created.status());
        long id = ((Number) created.map().get("id")).longValue();
        assertEquals("edge-production", created.map().get("slug"));

        Result duplicate = post("/api/host-groups", Map.of("name", "Edge – Production"), cookie);
        assertEquals(HttpStatus.BAD_REQUEST.getCode(), duplicate.status());
        assertTrue(asMap(duplicate.map().get("errors")).containsKey("name"));

        Result renamed = put("/api/host-groups/" + id,
                Map.of("name", "Edge – Staging", "description", "Edge staging"), cookie);
        assertEquals(HttpStatus.OK.getCode(), renamed.status());

        assertEquals(HttpStatus.NO_CONTENT.getCode(), delete("/api/host-groups/" + id, cookie).status());

        Result groups = getList("/api/host-groups", cookie);
        long webGroupId = groups.list().stream()
                .map(ApiTestSupport::asMap)
                .filter(group -> "web-tier-prod".equals(group.get("slug")))
                .map(group -> ((Number) group.get("id")).longValue())
                .findFirst()
                .orElseThrow();
        Result refused = delete("/api/host-groups/" + webGroupId, cookie);
        assertEquals(HttpStatus.CONFLICT.getCode(), refused.status());
        assertNotNull(refused.map().get("message"));
        assertTrue(getList("/api/host-groups", cookie).list().stream()
                .map(ApiTestSupport::asMap)
                .anyMatch(group -> "web-tier-prod".equals(group.get("slug"))), "the group must survive");
    }

    @Test
    void dashboardSummaryAggregatesEverything() {
        String cookie = sessionCookie();
        Result result = getMap("/api/dashboard/summary", cookie);

        assertEquals(HttpStatus.OK.getCode(), result.status());
        Map<String, Object> summary = result.map();
        int fleetPercent = ((Number) summary.get("fleetPercent")).intValue();
        assertTrue(fleetPercent >= 0 && fleetPercent <= 100);
        assertEquals(72, ((Number) summary.get("totalAssignments")).intValue());
        assertEquals(18, ((Number) summary.get("hostCount")).intValue());
        assertEquals(14, ((Number) summary.get("errataCount")).intValue());
        assertEquals(4, ((Number) summary.get("groupCount")).intValue());

        List<?> severities = (List<?>) summary.get("pendingBySeverity");
        assertEquals(4, severities.size(), "one counter per severity");
        long pending = severities.stream()
                .map(ApiTestSupport::asMap)
                .mapToLong(row -> ((Number) row.get("count")).longValue())
                .sum();
        assertEquals(((Number) summary.get("pendingAssignments")).longValue(), pending);

        assertTrue(((List<?>) summary.get("leastCompliantGroups")).size() <= 3);
        assertTrue(((List<?>) summary.get("upcomingWindows")).size() <= 3);
        assertTrue(((List<?>) summary.get("worstHosts")).size() <= 5);

        int previous = -1;
        for (Object row : (List<?>) summary.get("leastCompliantGroups")) {
            int percent = ((Number) asMap(row).get("compliancePercent")).intValue();
            assertTrue(percent >= previous, "least compliant groups are ordered ascending");
            previous = percent;
        }
    }
}
