# Protected Build Parameters

Let users start a job while reserving certain settings for administrators or
a designated group. The Pipeline receives each parameter under the same name
and with the same type whether or not the user saw it on the build form.

| Who starts the build? | What do they see? | What value does the Pipeline receive? |
| --- | --- | --- |
| Administrator (`Overall/Administer`) | Editable field | The submitted value, or the default |
| Member of the configured group | Editable field | The submitted value, or the default |
| Other user with `Job/Build` | No field | The default, including for API requests |
| Scheduled or other `SYSTEM` build | No build form | The default |

The `role` setting is a case-sensitive Jenkins, LDAP, or SSO **group name**
provided at authentication time, not a role from the Role Strategy plugin.
Group membership does not grant `Job/Build` permission.

## Build and install

The plugin requires Jenkins **2.426.3** or newer. Building it requires Maven
**3.8.1+** and JDK **11+**.

```shell
mvn verify
```

Upload `target/jenkins-parameter-by-role.hpi` under
**Manage Jenkins → Plugins → Advanced settings → Deploy Plugin** before
applying any job configuration that uses a protected parameter.

The `jenkins-parameter-by-role` plugin ID has not changed. Jobs saved with
previous package or class names still load. Use the class name in the example
below for new `raw` definitions.

## 1. Configure in the Jenkins UI

1. Open the job's **Configure → This project is parameterized → Add Parameter**
   menu and choose the appropriate **Protected … Parameter** type.
2. Set the name, default value, and optional **Allowed group**. Leave the
   group blank if only administrators should be able to override the value.
3. If replacing an existing parameter, keep its name and default value,
   remove the old definition with the same name, and save the job.

| Jenkins UI type | Pipeline symbol |
| --- | --- |
| Protected Boolean Parameter | `protectedBoolean` |
| Protected String Parameter | `protectedString` |
| Protected Choice Parameter | `protectedChoice` |

Existing Jenkinsfiles can keep using the legacy `adminOnly*` symbols.

For a choice parameter, enter one option per line. The first is the default.

## 2. Configure with YAML (Jenkins Job Builder)

### Optional `role` key with the adapter

You can add `role` to `bool`, `string`, and `choice` parameters. In this
example, `CLEAR_BUILD_CACHE` is protected, while anyone who can start the
build can edit `RUN_TESTS` because it has no `role`:

```yaml
- job:
    name: example-build
    parameters:
      - bool:
          name: CLEAR_BUILD_CACHE
          default: false
          description: Clear the build cache.
          role: release-operators
      - bool:
          name: RUN_TESTS
          default: true
          description: Run automated tests.
```

Save the example as `jobs.yaml`. Run the [adapter](jjb/jenkins_jobs_with_roles.py)
in the same Python environment where Jenkins Job Builder is installed. The
adapter was tested with Jenkins Job Builder 3.6.0 and does not modify the
installed package.

First, generate and inspect the XML without uploading anything:

```shell
python3 jjb/jenkins_jobs_with_roles.py test -o /tmp/job-xml jobs.yaml
```

The XML for `CLEAR_BUILD_CACHE` should contain `<role>release-operators</role>`.
The type of `RUN_TESTS` should remain `hudson.model.BooleanParameterDefinition`.
Then upload the job using the JJB configuration for your test Jenkins instance:

```shell
python3 jjb/jenkins_jobs_with_roles.py --conf jenkins_jobs.ini update jobs.yaml example-build
```

### `raw` YAML with standard `jenkins-jobs`

**Standard `jenkins-jobs` does not process the `role:` key.** To use it without
the adapter, replace the `bool` entry you want to protect in the job's
`parameters:` list with this `raw` entry:

```yaml
parameters:
  - raw:
      xml: |
        <io.jenkins.plugins.protectedbuildparameters.BooleanParameterDefinition plugin="jenkins-parameter-by-role">
          <name>CLEAR_BUILD_CACHE</name>
          <description>Clear the build cache.</description>
          <defaultValue>false</defaultValue>
          <role>release-operators</role>
        </io.jenkins.plugins.protectedbuildparameters.BooleanParameterDefinition>
```

Leave the other parameters unchanged. To restrict this field to administrators,
omit the `<role>` element from the XML. If JJB manages the job, define the
protection in YAML; otherwise the next `update` can overwrite changes you
saved in the Jenkins UI.

## Verify the setup

Open **Build with Parameters** as an administrator or a member of
`release-operators` and confirm the field is editable. Then open it as a
non-admin user who can start the job but is not in the group. The field
should be hidden, and the build should receive `false`. In both cases the
Pipeline reads the value from `params.CLEAR_BUILD_CACHE`.

## Scope

The plugin hides the field on the build form and enforces override permissions
when a build is queued. It is not a secret manager: parameter values may
appear in build history, API responses, or logs. Use existing Jenkins
permissions to restrict changes to job configuration, the Jenkinsfile, and
code that runs during builds.
