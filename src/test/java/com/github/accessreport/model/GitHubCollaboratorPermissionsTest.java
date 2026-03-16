package com.github.accessreport.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class GitHubCollaboratorPermissionsTest {

    @ParameterizedTest(name = "pull={0} triage={1} push={2} maintain={3} admin={4} => {5}")
    @CsvSource({
        "true,  false, false, false, false, read",
        "true,  true,  false, false, false, triage",
        "true,  true,  true,  false, false, write",
        "true,  true,  true,  true,  false, maintain",
        "true,  true,  true,  true,  true,  admin",
        "false, false, false, false, false, read",
    })
    @DisplayName("highestRole returns the correct permission level")
    void highestRole(boolean pull, boolean triage, boolean push, boolean maintain, boolean admin,
                     String expectedRole) {
        GitHubCollaborator.Permissions perms = new GitHubCollaborator.Permissions();
        perms.setPull(pull);
        perms.setTriage(triage);
        perms.setPush(push);
        perms.setMaintain(maintain);
        perms.setAdmin(admin);

        assertThat(perms.highestRole()).isEqualTo(expectedRole);
    }
}
