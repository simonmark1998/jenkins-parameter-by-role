# Admin-only Build Parameters

A Jenkins **Build with Parameters** oldalán a védett mezők csak az
`Overall/Administer` jogosultságú felhasználóknak jelennek meg. A `Job/Build`
jogosultság önmagában nem elég a felülíráshoz: a szerver a konfigurált
alapértéket használja akkor is, ha a kérés tartalmaz értéket. Az időzített és
egyéb `SYSTEM` identitással sorba tett futásoknál szintén az alapérték érvényes.

## Build és telepítés

Minimum Jenkins **2.426.3**, a fordításhoz Maven **3.8.1+** és JDK **11+**.

```shell
mvn verify
```

Az elkészült `target/jenkins-parameter-by-role.hpi` fájlt a
**Manage Jenkins → Plugins → Advanced settings → Deploy Plugin** oldalon
lehet telepíteni. A plugint a rá hivatkozó jobkonfiguráció alkalmazása előtt
kell telepíteni.

## Paraméter beállítása

A job **Configure → This project is parameterized** szakaszában a meglévő
paramétert cseréld a megfelelő típusúra, azonos névvel és alapértékkel.
Ne hagyd meg mellette a régi definíciót ugyanazzal a névvel.

| Típus a Jenkins felületén | Pipeline-szimbólum |
| --- | --- |
| Admin-only Boolean Parameter | `adminOnlyBoolean` |
| Admin-only String Parameter | `adminOnlyString` |
| Admin-only Choice Parameter | `adminOnlyChoice` |

A választólista értékei soronként adhatók meg; az első az alapérték.

### Példa: `CLEAR_BUILD_CACHE`

Egy build jobban az `Admin-only Boolean Parameter` típust állítsd be
`CLEAR_BUILD_CACHE` névvel, kikapcsolt **Set by default** értékkel.
Így a rendes és az időzített futások `false` értéket kapnak, az admin pedig
manuális indításkor bejelölheti a mezőt. A Jenkinsfile továbbra is
`params.CLEAR_BUILD_CACHE` néven olvassa a paramétert.

Jenkins Job Builderrel kezelt job esetén a forráskonfigurációban is át kell
vezetni a típuscserét, különben a következő jobfrissítés visszaírja a régi
definíciót. A `<parameterDefinitions>` alatt a korábbi
`hudson.model.BooleanParameterDefinition` elem helyett ezt kell generálni:

```xml
<io.github.simonmark1998.jenkins.adminparameters.AdminOnlyBooleanParameterDefinition plugin="jenkins-parameter-by-role">
  <name>CLEAR_BUILD_CACHE</name>
  <description>Clear the build cache (manual builds only).</description>
  <defaultValue>false</defaultValue>
</io.github.simonmark1998.jenkins.adminparameters.AdminOnlyBooleanParameterDefinition>
```

## Hatókör

A plugin az indítóűrlapon rejti el a mezőt, és sorba állításkor védi a
felülírást. Nem titokkezelő: a paraméterek értékei megjelenhetnek a build
előzményeiben, az API-ban vagy a naplóban. A job konfigurációjának, a
Jenkinsfile-nak vagy a buildben futó kódnak a módosítását a meglévő
Jenkins-jogosultságokkal kell korlátozni.
