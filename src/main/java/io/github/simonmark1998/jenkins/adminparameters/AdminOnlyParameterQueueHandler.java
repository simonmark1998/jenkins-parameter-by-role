package io.github.simonmark1998.jenkins.adminparameters;

import hudson.Extension;
import hudson.model.Action;
import hudson.model.Job;
import hudson.model.ParameterDefinition;
import hudson.model.ParameterValue;
import hudson.model.ParametersAction;
import hudson.model.ParametersDefinitionProperty;
import hudson.model.Queue;
import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@Extension(ordinal = -1000)
public final class AdminOnlyParameterQueueHandler extends Queue.QueueDecisionHandler {
    private static final Logger LOGGER = Logger.getLogger(AdminOnlyParameterQueueHandler.class.getName());

    @Override
    public boolean shouldSchedule(Queue.Task task, List<Action> actions) {
        if (!(task instanceof Job<?, ?>)) {
            return true;
        }
        Job<?, ?> job = (Job<?, ?>) task;
        ParametersDefinitionProperty property = job.getProperty(ParametersDefinitionProperty.class);
        if (property == null) {
            return true;
        }
        List<ParameterDefinition> protectedDefinitions = property.getParameterDefinitions().stream()
                .filter(AdminOnlyParameter.class::isInstance)
                .collect(Collectors.toList());
        if (protectedDefinitions.isEmpty()) {
            return true;
        }

        boolean canOverride = AdminOnlyParameter.canOverride();
        List<ParametersAction> supplied = actions.stream()
                .filter(ParametersAction.class::isInstance)
                .map(ParametersAction.class::cast)
                .collect(Collectors.toList());
        List<ParameterValue> defaults = new ArrayList<>();
        for (ParameterDefinition definition : protectedDefinitions) {
            if (canOverride && supplied.stream().anyMatch(action -> action.getParameter(definition.getName()) != null)) {
                continue;
            }
            ParameterValue value = definition.getDefaultParameterValue();
            if (value == null) {
                LOGGER.log(Level.WARNING, "Not scheduling {0}: admin-only parameter {1} has no default",
                        new Object[] {job.getFullName(), definition.getName()});
                return false;
            }
            defaults.add(value);
        }
        if (defaults.isEmpty()) {
            return true;
        }
        if (supplied.isEmpty()) {
            actions.add(new ParametersAction(defaults));
            return true;
        }

        // Update every action that could carry an override, not just the first one.
        boolean first = true;
        for (ListIterator<Action> iterator = actions.listIterator(); iterator.hasNext(); ) {
            Action action = iterator.next();
            if (action instanceof ParametersAction) {
                ParametersAction parameters = (ParametersAction) action;
                List<ParameterValue> replacements = first ? defaults : defaults.stream()
                        .filter(value -> parameters.getParameter(value.getName()) != null)
                        .collect(Collectors.toList());
                if (!replacements.isEmpty()) {
                    iterator.set(parameters.createUpdated(replacements));
                }
                first = false;
            }
        }
        return true;
    }
}
