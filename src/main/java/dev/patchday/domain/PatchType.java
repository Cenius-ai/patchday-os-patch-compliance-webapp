package dev.patchday.domain;

/** Kind of advisory: a security fix, a bug fix or an enhancement. */
public enum PatchType {
    SECURITY,
    BUGFIX,
    ENHANCEMENT
}
