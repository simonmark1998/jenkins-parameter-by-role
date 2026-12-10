package io.github.simonmark1998.jenkins.adminparameters;

import hudson.Extension;
import hudson.model.ParameterDefinition;
import hudson.model.ParameterValue;
import hudson.model.StringParameterDefinition;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.StaplerRequest;

public final class AdminOnlyStringParameterDefinition extends StringParameterDefinition implements AdminOnlyParameter {
    @DataBoundConstructor
    public AdminOnlyStringParameterDefinition(String name, String defaultValue, String description, boolean trim) {
        super(name, defaultValue, description, trim);
    }

    @Override
    public ParameterValue createValue(StaplerRequest request, JSONObject form) {
        return AdminOnlyParameter.canOverride() ? super.createValue(request, form) : getDefaultParameterValue();
    }

    @Override
    public ParameterValue createValue(String value) {
        return AdminOnlyParameter.canOverride() ? super.createValue(value) : getDefaultParameterValue();
    }

    @Override
    public ParameterDefinition copyWithDefaultValue(ParameterValue value) {
        return this;
    }

    @Extension
    @Symbol("adminOnlyString")
    public static final class DescriptorImpl extends AdminOnlyParameter.Descriptor {
        @Override
        public String getDisplayName() {
            return "Admin-only String Parameter";
        }
    }
}
