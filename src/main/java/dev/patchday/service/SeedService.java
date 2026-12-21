package dev.patchday.service;

import dev.patchday.domain.AppUser;
import dev.patchday.domain.Environment;
import dev.patchday.domain.Errata;
import dev.patchday.domain.Host;
import dev.patchday.domain.HostGroup;
import dev.patchday.domain.MaintenanceWindow;
import dev.patchday.domain.OsFamily;
import dev.patchday.domain.PatchAssignment;
import dev.patchday.domain.PatchStatus;
import dev.patchday.domain.PatchType;
import dev.patchday.domain.Severity;
import dev.patchday.repository.AppUserRepository;
import dev.patchday.repository.ErrataRepository;
import dev.patchday.repository.HostGroupRepository;
import dev.patchday.repository.HostRepository;
import dev.patchday.repository.MaintenanceWindowRepository;
import dev.patchday.repository.PatchAssignmentRepository;
import dev.patchday.security.PasswordHasher;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Loads the demo workspace on first boot: two operators, four host groups, eighteen hosts,
 * fourteen errata, 72 patch assignments and four maintenance windows.
 *
 * <p>Idempotent by construction — every insert is guarded by a lookup, and the whole method runs in
 * one transaction, so restarting the app never duplicates rows or overwrites an operator's edits.</p>
 */
@Singleton
public class SeedService {

    private static final Logger LOG = LoggerFactory.getLogger(SeedService.class);

    private final AppUserRepository users;
    private final HostGroupRepository groups;
    private final HostRepository hosts;
    private final ErrataRepository errata;
    private final PatchAssignmentRepository assignments;
    private final MaintenanceWindowRepository windows;
    private final PasswordHasher hasher;

    public SeedService(AppUserRepository users, HostGroupRepository groups, HostRepository hosts,
                       ErrataRepository errata, PatchAssignmentRepository assignments,
                       MaintenanceWindowRepository windows, PasswordHasher hasher) {
        this.users = users;
        this.groups = groups;
        this.hosts = hosts;
        this.errata = errata;
        this.assignments = assignments;
        this.windows = windows;
        this.hasher = hasher;
    }

    @Transactional
    public void seedIfEmpty() {
        seedUsers();
        Map<String, HostGroup> groupBySlug = seedGroups();
        Map<String, Host> hostByName = seedHosts(groupBySlug);
        Map<String, Errata> errataByAdvisory = seedErrata();
        seedAssignments(hostByName.values().stream().toList(), errataByAdvisory, groupBySlug);
        seedWindows(groupBySlug);

        LOG.info("Demo workspace ready: {} users, {} host groups, {} hosts, {} errata, {} patch assignments, {} maintenance windows",
                users.count(), groups.count(), hosts.count(), errata.count(), assignments.count(), windows.count());
    }

    private void seedUsers() {
        seedUser("cenius@cenius.ai", "Cenius Admin", "ADMIN", "cenius");
        seedUser("dana.okafor@patchday.dev", "Dana Okafor", "OPERATOR", "patchday");
    }

    private void seedUser(String email, String displayName, String role, String password) {
        if (users.findByEmail(email).isPresent()) {
            return;
        }
        users.save(new AppUser(email, hasher.hash(password), displayName, role));
        LOG.info("Seeded demo operator {}", email);
    }

    private Map<String, HostGroup> seedGroups() {
        List<String[]> definitions = List.of(
                new String[]{"Web Tier – Production", "web-tier-prod",
                        "Customer-facing nginx and application nodes behind the CDN."},
                new String[]{"Database Tier – Production", "db-tier-prod",
                        "Primary and replica database nodes for orders and billing."},
                new String[]{"Application – Staging", "app-staging",
                        "Pre-production cluster used for release verification."},
                new String[]{"Tools & Lab", "tools-lab",
                        "Jump hosts, CI runners and internal tooling."});
        for (String[] definition : definitions) {
            if (groups.findBySlug(definition[1]).isEmpty()) {
                groups.save(new HostGroup(definition[0], definition[1], definition[2]));
            }
        }
        return groups.findAll().stream().collect(Collectors.toMap(HostGroup::getSlug, Function.identity()));
    }

    private Map<String, Host> seedHosts(Map<String, HostGroup> groupBySlug) {
        record HostSeed(String hostname, OsFamily family, String version, Environment environment, String group) {
        }
        List<HostSeed> hostSeeds = List.of(
                new HostSeed("web01.prod.example.com", OsFamily.RHEL, "9.4", Environment.PRODUCTION, "web-tier-prod"),
                new HostSeed("web02.prod.example.com", OsFamily.RHEL, "9.4", Environment.PRODUCTION, "web-tier-prod"),
                new HostSeed("web03.prod.example.com", OsFamily.UBUNTU, "24.04 LTS", Environment.PRODUCTION, "web-tier-prod"),
                new HostSeed("web04.prod.example.com", OsFamily.UBUNTU, "24.04 LTS", Environment.PRODUCTION, "web-tier-prod"),
                new HostSeed("web05.prod.example.com", OsFamily.SLES, "15 SP6", Environment.PRODUCTION, "web-tier-prod"),
                new HostSeed("db01.prod.example.com", OsFamily.RHEL, "8.10", Environment.PRODUCTION, "db-tier-prod"),
                new HostSeed("db02.prod.example.com", OsFamily.RHEL, "8.10", Environment.PRODUCTION, "db-tier-prod"),
                new HostSeed("db03.prod.example.com", OsFamily.SLES, "15 SP6", Environment.PRODUCTION, "db-tier-prod"),
                new HostSeed("stg-app01.example.com", OsFamily.UBUNTU, "22.04 LTS", Environment.STAGING, "app-staging"),
                new HostSeed("stg-app02.example.com", OsFamily.UBUNTU, "22.04 LTS", Environment.STAGING, "app-staging"),
                new HostSeed("stg-app03.example.com", OsFamily.RHEL, "9.3", Environment.STAGING, "app-staging"),
                new HostSeed("stg-app04.example.com", OsFamily.DEBIAN, "12 (bookworm)", Environment.STAGING, "app-staging"),
                new HostSeed("lab-jump01.example.com", OsFamily.RHEL, "9.4", Environment.LAB, "tools-lab"),
                new HostSeed("lab-ci01.example.com", OsFamily.UBUNTU, "24.04 LTS", Environment.LAB, "tools-lab"),
                new HostSeed("lab-ci02.example.com", OsFamily.UBUNTU, "24.04 LTS", Environment.LAB, "tools-lab"),
                new HostSeed("lab-build01.example.com", OsFamily.RHEL, "9.3", Environment.LAB, "tools-lab"),
                new HostSeed("lab-vault01.example.com", OsFamily.SLES, "15 SP6", Environment.LAB, "tools-lab"),
                new HostSeed("lab-monitor01.example.com", OsFamily.DEBIAN, "12 (bookworm)", Environment.LAB, "tools-lab"));

        for (HostSeed seed : hostSeeds) {
            if (hosts.findByHostnameIgnoreCase(seed.hostname()).isEmpty()) {
                hosts.save(new Host(seed.hostname(), seed.family(), seed.version(), seed.environment(),
                        groupBySlug.get(seed.group())));
            }
        }
        return hosts.findAll().stream().collect(Collectors.toMap(Host::getHostname, Function.identity()));
    }

    private Map<String, Errata> seedErrata() {
        record ErrataSeed(String advisoryId, String title, String synopsis, Severity severity,
                         PatchType type, int issuedDaysAgo) {
        }
        List<ErrataSeed> seeds = List.of(
                new ErrataSeed("RHSA-2025:1487", "kernel: use-after-free in netfilter",
                        "A local attacker could escalate privileges through a use-after-free in nf_tables.",
                        Severity.CRITICAL, PatchType.SECURITY, 3),
                new ErrataSeed("RHSA-2025:1522", "openssl: X.509 certificate parsing flaw",
                        "Remote code execution while parsing a crafted certificate chain.",
                        Severity.CRITICAL, PatchType.SECURITY, 5),
                new ErrataSeed("USN-7412-1", "glibc: heap overflow in iconv()",
                        "Applications converting untrusted input can be crashed or hijacked.",
                        Severity.CRITICAL, PatchType.SECURITY, 8),
                new ErrataSeed("SUSE-SU-2025:3218", "php8: RCE in CGI mode",
                        "Crafted query strings can execute arbitrary code under the php-cgi SAPI.",
                        Severity.CRITICAL, PatchType.SECURITY, 11),
                new ErrataSeed("RHSA-2025:1364", "sudo: NOPASSWD restriction bypass",
                        "A misconfigured sudoers rule can be bypassed by a permitted user.",
                        Severity.IMPORTANT, PatchType.SECURITY, 14),
                new ErrataSeed("USN-7390-2", "openssh: pre-authentication information leak",
                        "An unauthenticated peer can read part of process memory.",
                        Severity.IMPORTANT, PatchType.SECURITY, 17),
                new ErrataSeed("SUSE-SU-2025:3086", "libxml2: out-of-bounds read in XPath",
                        "Parsing untrusted XML can crash services that validate documents.",
                        Severity.IMPORTANT, PatchType.SECURITY, 21),
                new ErrataSeed("RHSA-2025:1289", "NetworkManager: DHCP renewal regression",
                        "Leases fail to renew on bonded interfaces after 24 hours of uptime.",
                        Severity.IMPORTANT, PatchType.BUGFIX, 24),
                new ErrataSeed("USN-7361-1", "curl: TLS session reuse disclosure",
                        "Connection reuse can leak response bytes between requests.",
                        Severity.MODERATE, PatchType.SECURITY, 28),
                new ErrataSeed("RHSA-2025:1204", "systemd-journald: rotated logs truncated",
                        "Journal files rotate early once the vacuum threshold is reached.",
                        Severity.MODERATE, PatchType.BUGFIX, 33),
                new ErrataSeed("SUSE-SU-2025:2994", "python3-base: zoneinfo backport",
                        "Brings the newer tzdata handling to long-lived SLES installations.",
                        Severity.MODERATE, PatchType.ENHANCEMENT, 38),
                new ErrataSeed("RHSA-2025:1155", "tmux: status bar redraw artefacts",
                        "The status line renders stale segments after a client resize.",
                        Severity.LOW, PatchType.BUGFIX, 44),
                new ErrataSeed("USN-7333-1", "tar: symlink handling in extract",
                        "Extraction follows symlinks in a way that can surprise scripts.",
                        Severity.LOW, PatchType.SECURITY, 52),
                new ErrataSeed("SUSE-SU-2025:2871", "ca-certificates: trust store refresh",
                        "Refreshes the Mozilla CA bundle shipped with the distribution.",
                        Severity.LOW, PatchType.ENHANCEMENT, 61));

        for (ErrataSeed seed : seeds) {
            if (errata.findByAdvisoryIdIgnoreCase(seed.advisoryId()).isEmpty()) {
                errata.save(new Errata(seed.advisoryId(), seed.title(), seed.synopsis(), seed.severity(),
                        seed.type(), LocalDate.now().minusDays(seed.issuedDaysAgo())));
            }
        }
        return errata.findAll().stream().collect(Collectors.toMap(Errata::getAdvisoryId, Function.identity()));
    }

    private void seedAssignments(List<Host> allHosts, Map<String, Errata> errataByAdvisory,
                                 Map<String, HostGroup> groupBySlug) {
        if (assignments.count() > 0) {
            return;
        }
        List<Errata> catalogue = new ArrayList<>(errataByAdvisory.values());
        catalogue.sort((a, b) -> a.getAdvisoryId().compareTo(b.getAdvisoryId()));

        // Roughly how much of each group has already been patched, so the compliance bands differ.
        Map<String, Double> patchedRatio = Map.of(
                "web-tier-prod", 0.85,
                "db-tier-prod", 1.0,
                "app-staging", 0.5,
                "tools-lab", 0.75);

        int hostIndex = 0;
        for (Host host : allHosts) {
            double ratio = patchedRatio.getOrDefault(host.getHostGroup().getSlug(), 0.5);
            int appliedTarget = (int) Math.round(4 * ratio) + (hostIndex % 3) - 1;
            appliedTarget = Math.max(0, Math.min(4, appliedTarget));
            for (int slot = 0; slot < 4; slot++) {
                Errata erratum = catalogue.get((hostIndex * 3 + slot * 4) % catalogue.size());
                if (assignments.existsByHostIdAndErrataId(host.getId(), erratum.getId())) {
                    continue;
                }
                boolean applied = slot < appliedTarget;
                Instant assignedAt = Instant.now().minus(30L - hostIndex, ChronoUnit.HOURS)
                        .minus(slot * 6L, ChronoUnit.HOURS);
                PatchAssignment assignment = new PatchAssignment(host, erratum,
                        applied ? PatchStatus.APPLIED : PatchStatus.PENDING, assignedAt);
                if (applied) {
                    assignment.setAppliedAt(assignedAt.plus(3, ChronoUnit.HOURS));
                }
                assignments.save(assignment);
            }
            hostIndex++;
        }
    }

    private void seedWindows(Map<String, HostGroup> groupBySlug) {
        if (windows.count() > 0) {
            return;
        }
        LocalDateTime base = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS);
        saveWindow("Web tier – monthly security rollup", groupBySlug.get("web-tier-prod"),
                base.plusDays(2).withHour(22).withMinute(0),
                base.plusDays(3).withHour(2).withMinute(0),
                "Rolling reboot of the web tier behind the load balancer.");
        saveWindow("Database – critical kernel patch", groupBySlug.get("db-tier-prod"),
                LocalDateTime.now().minusHours(1),
                LocalDateTime.now().plusHours(3),
                "Failover rehearsal followed by the kernel update on both primaries.");
        saveWindow("Staging – release verification", groupBySlug.get("app-staging"),
                base.minusDays(6).withHour(9).withMinute(0),
                base.minusDays(6).withHour(13).withMinute(0),
                "Patch staging to the release candidate and re-run the smoke suite.");
        saveWindow("Tools & Lab – quarterly refresh", groupBySlug.get("tools-lab"),
                base.plusDays(9).withHour(9).withMinute(0),
                base.plusDays(9).withHour(15).withMinute(0),
                "Quarterly refresh of the CI runners and jump hosts.");
    }

    private void saveWindow(String name, HostGroup group, LocalDateTime startsAt, LocalDateTime endsAt,
                            String notes) {
        if (group == null) {
            return;
        }
        boolean alreadyThere = windows.findByHostGroupId(group.getId()).stream()
                .anyMatch(existing -> existing.getName().equals(name));
        if (!alreadyThere) {
            windows.save(new MaintenanceWindow(name, group, startsAt, endsAt, notes));
        }
    }
}
