#!/usr/bin/env python3
"""Opt-in Jenkins Job Builder command with group-protected parameters."""

from collections.abc import Mapping
from functools import wraps
from xml.etree import ElementTree as XML

from jenkins_jobs.cli.entry import main
from jenkins_jobs.errors import JenkinsJobsException
from jenkins_jobs.modules import parameters
from jenkins_jobs.registry import ModuleRegistry

PLUGIN = "jenkins-parameter-by-role"
PACKAGE = "io.github.simonmark1998.jenkins.adminparameters"
SUPPORTED = {
    "bool": ("bool_param", "Boolean"),
    "string": ("string_param", "String"),
    "choice": ("choice_param", "Choice"),
}


def protected(generator, parameter_type):
    @wraps(generator)
    def generate(registry, parent, data):
        if "role" not in data:
            return generator(registry, parent, data)
        role = data["role"]
        if not isinstance(role, str) or not role.strip():
            raise JenkinsJobsException("'role' must be a non-empty Jenkins group name")

        generator(registry, parent, {key: value for key, value in data.items() if key != "role"})
        definition = parent[-1]
        definition.tag = "{}.AdminOnly{}ParameterDefinition".format(PACKAGE, parameter_type)
        definition.set("plugin", PLUGIN)
        XML.SubElement(definition, "role").text = role.strip()

    return generate


def reject_unsupported_role(dispatch):
    @wraps(dispatch)
    def dispatch_with_roles(self, component_type, xml_parent, component, *args, **kwargs):
        if component_type == "parameter" and isinstance(component, Mapping):
            for name, config in component.items():
                if name not in SUPPORTED and isinstance(config, Mapping) and "role" in config:
                    raise JenkinsJobsException("'role' is not supported on parameter type {!r}".format(name))
        return dispatch(self, component_type, xml_parent, component, *args, **kwargs)

    return dispatch_with_roles


if __name__ == "__main__":
    for generator_name, parameter_type in SUPPORTED.values():
        generator = getattr(parameters, generator_name)
        setattr(parameters, generator_name, protected(generator, parameter_type))
    ModuleRegistry.dispatch = reject_unsupported_role(ModuleRegistry.dispatch)
    main()
