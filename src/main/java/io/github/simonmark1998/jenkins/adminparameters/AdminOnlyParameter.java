package io.github.simonmark1998.jenkins.adminparameters;

import hudson.security.ACL;
import jenkins.model.Jenkins;
import org.springframework.security.core.Authentication;

public interface AdminOnlyParameter {
    String getRole();

    default boolean isOverrideAllowed() {
        Authentication authentication = Jenkins.getAuthentication2();
        if (ACL.SYSTEM2.equals(authentication) || ACL.isAnonymous2(authentication)
                || !authentication.isAuthenticated()) {
            return false;
        }
        if (Jenkins.get().getACL().hasPermission2(authentication, Jenkins.ADMINISTER)) {
            return true;
        }
        String role = getRole();
        return role != null && !role.isBlank() && authentication.getAuthorities().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }
}
