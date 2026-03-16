package com.github.accessreport.exception;

/**
 * Thrown when the requested GitHub organization is not found or not accessible.
 */
public class OrganizationNotFoundException extends RuntimeException {

    public OrganizationNotFoundException(String orgName) {
        super("GitHub organization not found or not accessible: " + orgName);
    }
}
