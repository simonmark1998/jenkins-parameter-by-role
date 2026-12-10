package io.github.simonmark1998.jenkins.adminparameters;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Extension;
import hudson.Util;
import hudson.model.ChoiceParameterDefinition;
import hudson.model.ParameterDefinition;
import hudson.model.ParameterValue;
import hudson.model.StringParameterValue;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.DataBoundSetter;
import org.kohsuke.stapler.StaplerRequest;

@SuppressFBWarnings(value = "EQ_DOESNT_OVERRIDE_EQUALS",
        justification = "Jenkins ParameterDefinition compares subclass fields, including role, through XStream.")
public final class AdminOnlyChoiceParameterDefinition extends ChoiceParameterDefinition implements AdminOnlyParameter {
    private String role;

    @DataBoundConstructor
    public AdminOnlyChoiceParameterDefinition(String name, String choices, String description) {
        super(name, requireChoices(choices), description);
    }

    @Override
    public String getRole() {
        return role;
    }

    @DataBoundSetter
    public void setRole(String role) {
        this.role = Util.fixEmptyAndTrim(role);
    }

    private static String requireChoices(String choices) {
        if (choices == null || !areValidChoices(choices)) {
            throw new IllegalArgumentException("An admin-only choice parameter needs at least one choice.");
        }
        return choices;
    }

    @Override
    public ParameterValue createValue(StaplerRequest request, JSONObject form) {
        return isOverrideAllowed() ? super.createValue(request, form) : getDefaultParameterValue();
    }

    @Override
    public StringParameterValue createValue(String value) {
        return isOverrideAllowed() ? super.createValue(value) : getDefaultParameterValue();
    }

    @Override
    public ParameterDefinition copyWithDefaultValue(ParameterValue value) {
        return this;
    }

    @Extension
    @Symbol("adminOnlyChoice")
    public static final class DescriptorImpl extends ParameterDescriptor {
        @Override
        public String getDisplayName() {
            return "Protected Choice Parameter";
        }
    }
}
