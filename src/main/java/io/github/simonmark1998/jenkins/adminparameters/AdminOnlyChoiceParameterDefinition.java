package io.github.simonmark1998.jenkins.adminparameters;

import hudson.Extension;
import hudson.model.ChoiceParameterDefinition;
import hudson.model.ParameterDefinition;
import hudson.model.ParameterValue;
import hudson.model.StringParameterValue;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.StaplerRequest;

public final class AdminOnlyChoiceParameterDefinition extends ChoiceParameterDefinition implements AdminOnlyParameter {
    @DataBoundConstructor
    public AdminOnlyChoiceParameterDefinition(String name, String choices, String description) {
        super(name, requireChoices(choices), description);
    }

    private static String requireChoices(String choices) {
        if (choices == null || !areValidChoices(choices)) {
            throw new IllegalArgumentException("An admin-only choice parameter needs at least one choice.");
        }
        return choices;
    }

    @Override
    public ParameterValue createValue(StaplerRequest request, JSONObject form) {
        return AdminOnlyParameter.canOverride() ? super.createValue(request, form) : getDefaultParameterValue();
    }

    @Override
    public StringParameterValue createValue(String value) {
        return AdminOnlyParameter.canOverride() ? super.createValue(value) : getDefaultParameterValue();
    }

    @Override
    public ParameterDefinition copyWithDefaultValue(ParameterValue value) {
        return this;
    }

    @Extension
    @Symbol("adminOnlyChoice")
    public static final class DescriptorImpl extends AdminOnlyParameter.Descriptor {
        @Override
        public String getDisplayName() {
            return "Admin-only Choice Parameter";
        }
    }
}
