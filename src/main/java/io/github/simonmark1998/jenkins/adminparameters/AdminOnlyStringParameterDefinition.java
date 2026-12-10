package io.github.simonmark1998.jenkins.adminparameters;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Extension;
import hudson.Util;
import hudson.model.ParameterDefinition;
import hudson.model.ParameterValue;
import hudson.model.StringParameterDefinition;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.DataBoundSetter;
import org.kohsuke.stapler.StaplerRequest;

@SuppressFBWarnings(value = "EQ_DOESNT_OVERRIDE_EQUALS",
        justification = "Jenkins ParameterDefinition compares subclass fields, including role, through XStream.")
public final class AdminOnlyStringParameterDefinition extends StringParameterDefinition implements AdminOnlyParameter {
    private String role;

    @DataBoundConstructor
    public AdminOnlyStringParameterDefinition(String name, String defaultValue, String description, boolean trim) {
        super(name, defaultValue, description, trim);
    }

    @Override
    public String getRole() {
        return role;
    }

    @DataBoundSetter
    public void setRole(String role) {
        this.role = Util.fixEmptyAndTrim(role);
    }

    @Override
    public ParameterValue createValue(StaplerRequest request, JSONObject form) {
        return isOverrideAllowed() ? super.createValue(request, form) : getDefaultParameterValue();
    }

    @Override
    public ParameterValue createValue(String value) {
        return isOverrideAllowed() ? super.createValue(value) : getDefaultParameterValue();
    }

    @Override
    public ParameterDefinition copyWithDefaultValue(ParameterValue value) {
        return this;
    }

    @Extension
    @Symbol("adminOnlyString")
    public static final class DescriptorImpl extends ParameterDescriptor {
        @Override
        public String getDisplayName() {
            return "Protected String Parameter";
        }
    }
}
