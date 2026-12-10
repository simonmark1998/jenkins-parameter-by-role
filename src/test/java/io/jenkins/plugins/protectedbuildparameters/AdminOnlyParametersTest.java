package io.jenkins.plugins.protectedbuildparameters;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import hudson.model.BooleanParameterValue;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.Item;
import hudson.model.ParametersAction;
import hudson.model.ParametersDefinitionProperty;
import hudson.model.StringParameterDefinition;
import hudson.model.StringParameterValue;
import hudson.security.ACL;
import hudson.triggers.TimerTrigger;
import java.io.StringReader;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import javax.xml.transform.stream.StreamSource;
import jenkins.model.Jenkins;
import net.sf.json.JSONArray;
import net.sf.json.JSONObject;
import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.htmlunit.html.HtmlCheckBoxInput;
import org.htmlunit.html.HtmlForm;
import org.htmlunit.html.HtmlPage;
import org.htmlunit.html.HtmlSelect;
import org.htmlunit.html.HtmlTextInput;
import org.htmlunit.util.NameValuePair;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockAuthorizationStrategy;

public class AdminOnlyParametersTest {
    @Rule
    public JenkinsRule j = new JenkinsRule();

    private FreeStyleProject project;

    @Before
    public void setUp() throws Exception {
        JenkinsRule.DummySecurityRealm realm = j.createDummySecurityRealm();
        realm.addGroups("operator", "release-operators");
        j.jenkins.setSecurityRealm(realm);
        j.jenkins.setAuthorizationStrategy(new MockAuthorizationStrategy()
                .grant(Jenkins.ADMINISTER).everywhere().to("admin")
                .grant(Jenkins.READ, Item.READ, Item.BUILD).everywhere().to("builder", "operator"));
        project = j.createFreeStyleProject("parameterized");
        project.setQuietPeriod(0);
        project.addProperty(new ParametersDefinitionProperty(
                new AdminOnlyBooleanParameterDefinition("RESET_CACHE", false, "Reset the cache"),
                new AdminOnlyStringParameterDefinition("IMAGE", "default-image", "Builder image", true),
                new AdminOnlyChoiceParameterDefinition("STORAGE", "NAND\nEMMC", "Storage type"),
                new StringParameterDefinition("PUBLIC", "public-default")));
    }

    @Test
    public void regularUserDoesNotReceiveControlsAndBuildUsesDefaults() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient().login("builder")) {
            HtmlPage page = buildPage(client);
            for (String name : List.of("RESET_CACHE", "IMAGE", "STORAGE")) {
                assertTrue(name, page.getByXPath(parameter(name, "input")).isEmpty());
            }
            assertFalse(page.asXml().contains("default-image"));
            assertFalse(page.asXml().contains("EMMC"));
            HtmlForm form = page.getFormByName("parameters");
            field(page, "PUBLIC", "input", HtmlTextInput.class).setValue("regular-value");
            j.submit(form);
            assertValues(1, false, "default-image", "NAND", "regular-value");
        }
    }

    @Test
    public void adminCanEditAllThreeTypesInBuildForm() throws Exception {
        try (JenkinsRule.WebClient client = j.createWebClient().login("admin")) {
            HtmlPage page = buildPage(client);
            field(page, "RESET_CACHE", "input", HtmlCheckBoxInput.class).setChecked(true);
            field(page, "IMAGE", "input", HtmlTextInput.class).setValue("  custom-image  ");
            HtmlSelect storage = field(page, "STORAGE", "select", HtmlSelect.class);
            storage.setSelectedAttribute("EMMC", true);
            field(page, "PUBLIC", "input", HtmlTextInput.class).setValue("admin-value");
            j.submit(page.getFormByName("parameters"));
            assertValues(1, true, "custom-image", "EMMC", "admin-value");
        }
    }

    @Test
    public void submittedOverridesRequireAdminInBothHttpEntryPoints() throws Exception {
        try (JenkinsRule.WebClient builder = j.createWebClient().login("builder");
                JenkinsRule.WebClient admin = j.createWebClient().login("admin")) {
            JSONObject form = new JSONObject();
            JSONArray parameters = new JSONArray();
            parameters.add(JSONObject.fromObject("{\"name\":\"RESET_CACHE\",\"value\":true}"));
            parameters.add(JSONObject.fromObject("{\"name\":\"IMAGE\",\"value\":\"other-image\"}"));
            parameters.add(JSONObject.fromObject("{\"name\":\"STORAGE\",\"value\":\"not-a-choice\"}"));
            parameters.add(JSONObject.fromObject("{\"name\":\"PUBLIC\",\"value\":\"form-value\"}"));
            form.put("parameter", parameters);
            post(builder, "build", List.of(new NameValuePair("json", form.toString())));
            assertValues(1, false, "default-image", "NAND", "form-value");

            List<NameValuePair> overrides = List.of(
                    new NameValuePair("RESET_CACHE", "true"),
                    new NameValuePair("IMAGE", "api-image"),
                    new NameValuePair("STORAGE", "EMMC"),
                    new NameValuePair("PUBLIC", "api-value"));
            post(builder, "buildWithParameters", overrides);
            assertValues(2, false, "default-image", "NAND", "api-value");
            post(admin, "buildWithParameters", overrides);
            assertValues(3, true, "api-image", "EMMC", "api-value");
        }
    }

    @Test
    public void systemBuildGetsConfiguredDefaultsEvenWithSuppliedParameters() throws Exception {
        FreeStyleBuild build;
        try (var ignored = ACL.as2(ACL.SYSTEM2)) {
            build = project.scheduleBuild2(0, new TimerTrigger.TimerTriggerCause(), new ParametersAction(
                    new BooleanParameterValue("RESET_CACHE", true),
                    new StringParameterValue("IMAGE", "other-image"),
                    new StringParameterValue("STORAGE", "EMMC"),
                    new StringParameterValue("PUBLIC", "upstream-value"))).get();
        }
        assertEquals(1, build.getNumber());
        assertValues(1, false, "default-image", "NAND", "upstream-value");
    }

    @Test
    public void groupMembershipIsCheckedPerParameterOnTheFormAndApi() throws Exception {
        ParametersDefinitionProperty property = project.getProperty(ParametersDefinitionProperty.class);
        ((AdminOnlyBooleanParameterDefinition) property.getParameterDefinition("RESET_CACHE"))
                .setRole("release-operators");
        ((AdminOnlyStringParameterDefinition) property.getParameterDefinition("IMAGE"))
                .setRole("build-images");
        ((AdminOnlyChoiceParameterDefinition) property.getParameterDefinition("STORAGE"))
                .setRole("release-operators");
        try (JenkinsRule.WebClient operator = j.createWebClient().login("operator");
                JenkinsRule.WebClient builder = j.createWebClient().login("builder");
                JenkinsRule.WebClient admin = j.createWebClient().login("admin")) {
            HtmlPage page = buildPage(operator);
            assertTrue(page.getByXPath(parameter("IMAGE", "input")).isEmpty());
            assertTrue(buildPage(builder).getByXPath(parameter("RESET_CACHE", "input")).isEmpty());
            field(page, "RESET_CACHE", "input", HtmlCheckBoxInput.class).setChecked(true);
            field(page, "STORAGE", "select", HtmlSelect.class).setSelectedAttribute("EMMC", true);
            j.submit(page.getFormByName("parameters"));
            assertValues(1, true, "default-image", "EMMC", "public-default");

            List<NameValuePair> overrides = List.of(
                    new NameValuePair("RESET_CACHE", "true"),
                    new NameValuePair("IMAGE", "api-image"),
                    new NameValuePair("STORAGE", "EMMC"));
            post(operator, "buildWithParameters", overrides);
            assertValues(2, true, "default-image", "EMMC", "public-default");
            post(builder, "buildWithParameters", overrides);
            assertValues(3, false, "default-image", "NAND", "public-default");
            post(admin, "buildWithParameters", overrides);
            assertValues(4, true, "api-image", "EMMC", "public-default");
        }
    }

    @Test
    public void definitionsSurviveJobConfigurationRoundTrip() throws Exception {
        ParametersDefinitionProperty before = project.getProperty(ParametersDefinitionProperty.class);
        ((AdminOnlyBooleanParameterDefinition) before.getParameterDefinition("RESET_CACHE"))
                .setRole("release-operators");
        try (JenkinsRule.WebClient client = j.createWebClient().login("admin")) {
            HtmlPage page = client.getPage(new URL(j.getURL(), project.getUrl() + "configure"));
            j.submit(page.getFormByName("config"));
        }
        ParametersDefinitionProperty property = project.getProperty(ParametersDefinitionProperty.class);
        assertNotNull(property);
        for (String name : List.of("RESET_CACHE", "IMAGE", "STORAGE")) {
            assertTrue(name, property.getParameterDefinition(name) instanceof AdminOnlyParameter);
        }
        AdminOnlyBooleanParameterDefinition saved =
                (AdminOnlyBooleanParameterDefinition) property.getParameterDefinition("RESET_CACHE");
        assertEquals("release-operators", saved.getRole());
        assertEquals(before.getParameterDefinition("RESET_CACHE"), saved);
        AdminOnlyBooleanParameterDefinition adminOnly =
                new AdminOnlyBooleanParameterDefinition("RESET_CACHE", false, "Reset the cache");
        assertNotEquals(adminOnly, saved);
        project.scheduleBuild2(0).get();
        assertValues(1, false, "default-image", "NAND", "public-default");
    }

    @Test
    public void legacyJobXmlPreservesProtectedParametersAndGroup() throws Exception {
        ParametersDefinitionProperty before = project.getProperty(ParametersDefinitionProperty.class);
        ((AdminOnlyBooleanParameterDefinition) before.getParameterDefinition("RESET_CACHE"))
                .setRole("release-operators");
        project.save();

        String legacyPackage = "io.github.simonmark1998.jenkins.adminparameters";
        String currentPackage = getClass().getPackageName();
        String legacyXml = project.getConfigFile().asString().replace(currentPackage, legacyPackage);
        project.updateByXml(new StreamSource(new StringReader(legacyXml)));

        ParametersDefinitionProperty after = project.getProperty(ParametersDefinitionProperty.class);
        for (String name : List.of("RESET_CACHE", "IMAGE", "STORAGE")) {
            assertTrue(name, after.getParameterDefinition(name) instanceof AdminOnlyParameter);
            assertEquals(before.getParameterDefinition(name), after.getParameterDefinition(name));
        }
        project.save();
        String savedXml = project.getConfigFile().asString();
        assertTrue(savedXml.contains(currentPackage + ".AdminOnlyBooleanParameterDefinition"));
        assertFalse(savedXml.contains(legacyPackage));
    }

    private HtmlPage buildPage(JenkinsRule.WebClient client) throws Exception {
        client.getOptions().setThrowExceptionOnFailingStatusCode(false);
        HtmlPage page = client.getPage(new URL(j.getURL(), project.getUrl() + "build"));
        assertEquals(405, page.getWebResponse().getStatusCode());
        client.getOptions().setThrowExceptionOnFailingStatusCode(true);
        return page;
    }

    private static String parameter(String name, String control) {
        return "//form[@name='parameters']//div[@name='parameter'][input[@name='name' and @value='"
                + name + "']]//" + control + "[@name='value']";
    }

    private static <T> T field(HtmlPage page, String name, String control, Class<T> type) {
        Object element = page.getFirstByXPath(parameter(name, control));
        assertNotNull(name, element);
        return type.cast(element);
    }

    private void post(JenkinsRule.WebClient client, String endpoint, List<NameValuePair> parameters) throws Exception {
        WebRequest request = new WebRequest(new URL(j.getURL(), project.getUrl() + endpoint), HttpMethod.POST);
        request.setRequestParameters(new ArrayList<>(parameters));
        client.addCrumb(request);
        assertEquals(201, client.getPage(request).getWebResponse().getStatusCode());
    }

    private void assertValues(int number, boolean reset, String image, String storage, String publicValue)
            throws Exception {
        j.waitUntilNoActivity();
        FreeStyleBuild build = project.getBuildByNumber(number);
        assertNotNull(build);
        j.assertBuildStatusSuccess(build);
        ParametersAction values = build.getAction(ParametersAction.class);
        assertNotNull(values);
        assertEquals(reset, values.getParameter("RESET_CACHE").getValue());
        assertEquals(image, values.getParameter("IMAGE").getValue());
        assertEquals(storage, values.getParameter("STORAGE").getValue());
        assertEquals(publicValue, values.getParameter("PUBLIC").getValue());
    }
}
