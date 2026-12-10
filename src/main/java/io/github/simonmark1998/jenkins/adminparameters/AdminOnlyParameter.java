package io.github.simonmark1998.jenkins.adminparameters;

import hudson.model.ParameterDefinition.ParameterDescriptor;
import hudson.security.ACL;
import jenkins.model.Jenkins;
import org.springframework.security.core.Authentication;

interface AdminOnlyParameter {
    static boolean canOverride() {
        Authentication authentication = Jenkins.getAuthentication2();
        // Internal triggers do not have a requesting administrator.
        return !ACL.SYSTEM2.equals(authentication)
                && Jenkins.get().getACL().hasPermission2(authentication, Jenkins.ADMINISTER);
    }

    abstract class Descriptor extends ParameterDescriptor {
        public final boolean isOverrideAllowed() {
            return canOverride();
        }
    }
}
