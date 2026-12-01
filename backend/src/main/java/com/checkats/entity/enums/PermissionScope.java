package com.checkats.entity.enums;

/**
 * How far a module permission reaches, ordered from narrowest to widest. A wider scope includes the narrower ones.
 */
public enum PermissionScope {
    /** The role has no scope for the module: the module is hidden and its endpoints return 403. */
    NONE,
    /** Only the user's own records. */
    SELF,
    /** Only the user's own department. */
    DEPARTMENT,
    /** Every department in the institution. */
    ALL;

    public boolean includes(PermissionScope other) {
        return compareTo(other) >= 0;
    }
}
