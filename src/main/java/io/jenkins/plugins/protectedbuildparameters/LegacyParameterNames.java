package io.jenkins.plugins.protectedbuildparameters;

import hudson.init.InitMilestone;
import hudson.init.Initializer;
import hudson.model.Items;
import hudson.model.ParameterDefinition;
import java.util.List;

public final class LegacyParameterNames {
    private LegacyParameterNames() {}

    @Initializer(after = InitMilestone.PLUGINS_STARTED, before = InitMilestone.JOB_LOADED)
    public static void registerAliases() {
        for (Class<? extends ParameterDefinition> type : List.of(
                BooleanParameterDefinition.class, StringParameterDefinition.class, ChoiceParameterDefinition.class)) {
            String legacyName = ".AdminOnly" + type.getSimpleName();
            Items.XSTREAM2.addCompatibilityAlias(
                    "io.github.simonmark1998.jenkins.adminparameters" + legacyName, type);
            Items.XSTREAM2.addCompatibilityAlias(type.getPackageName() + legacyName, type);
        }
    }
}
