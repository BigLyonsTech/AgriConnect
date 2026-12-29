package com.agriconnect.auth.entity;

public enum Role {
    OWNER,
    ADMIN,
    FARMER,
    BUYER,
    /** Runs the platform itself and settles disputes. Created only by PlatformAdminSetup. */
    PLATFORM_ADMIN
}
