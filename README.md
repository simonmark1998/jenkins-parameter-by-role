# Protected Build Parameters

A plugin akkor hasznos, ha bárki elindíthat egy jobot, de egyes beállításokat
csak az adminisztrátorok vagy egy kijelölt csoport módosíthatnak. A Pipeline
ugyanazon a néven és ugyanazzal a típussal kapja meg a paramétert, akár látta a
felhasználó az indítóűrlapon, akár nem.

| Ki indítja a buildet? | Mit lát? | Milyen értéket kap a Pipeline? |
| --- | --- | --- |
| Admin (`Overall/Administer`) | Szerkeszthető mező | A beküldött érték, vagy az alapérték |
| A megadott csoport tagja | Szerkeszthető mező | A beküldött érték, vagy az alapérték |
| Más felhasználó `Job/Build` joggal | Nincs mező | Az alapérték, API-hívásnál is |
| Időzített vagy egyéb `SYSTEM` futás | Nincs indítóűrlap | Az alapérték |

A `role` a hitelesítéskor kapott Jenkins-, LDAP- vagy SSO-**csoportnév**,
nem a Role Strategy plugin szerepköre. A nevet kis- és nagybetűhelyesen add
meg. A csoporttagság nem ad `Job/Build` jogosultságot.

## Build és telepítés

Minimum Jenkins **2.426.3**, a fordításhoz Maven **3.8.1+** és JDK **11+**.

```shell
mvn verify
```

Töltsd fel a `target/jenkins-parameter-by-role.hpi` fájlt a
**Manage Jenkins → Plugins → Advanced settings → Deploy Plugin** oldalon.
Ezt a védett paramétert használó jobkonfiguráció alkalmazása előtt tedd meg.

Az 1.2.0 verzió ugyanazzal a `jenkins-parameter-by-role` azonosítóval frissíti a
bővítményt. A korábbi Java-csomagnévvel mentett jobok továbbra is betölthetők.
Új `raw` definícióknál az alábbi példában szereplő csomagnevet használd.

## 1. Beállítás a Jenkins felületén

1. A job **Configure → This project is parameterized → Add Parameter**
   menüjében válaszd ki a megfelelő **Protected … Parameter** típust.
2. Add meg a nevet, az alapértéket és az opcionális **Allowed group** mezőt.
   Ha a csoportot üresen hagyod, a paramétert csak az adminok írhatják felül.
3. Ha egy meglévő paramétert védesz, tartsd meg a nevét és az alapértékét, és
   töröld a régi, azonos nevű definíciót. Mentsd a jobot.

| Típus a Jenkins felületén | Pipeline-szimbólum |
| --- | --- |
| Protected Boolean Parameter | `adminOnlyBoolean` |
| Protected String Parameter | `adminOnlyString` |
| Protected Choice Parameter | `adminOnlyChoice` |

A Choice paraméter értékei soronként adhatók meg; az első az alapérték.

## 2. Beállítás YAML-ból (Jenkins Job Builder)

### Opcionális `role` kulcs az adapterrel

A `role` kulcs `bool`, `string` és `choice` paraméterhez adható meg. Ebben a
példában a `CLEAR_BUILD_CACHE` védett, a `RUN_TESTS` pedig minden buildindító
számára szerkeszthető, mert nincs mellette `role`:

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

Mentsd a példát `jobs.yaml` néven. A [külön indítható adaptert](jjb/jenkins_jobs_with_roles.py)
ugyanabban a Python-környezetben futtasd, amelyikben a Job Builder telepítve van.
Az adaptert Jenkins Job Builder 3.6.0-val teszteltük; a telepített Job Buildert
nem módosítja.

Először generáld le és ellenőrizd az XML-t, ez még nem tölt fel semmit:

```shell
python3 jjb/jenkins_jobs_with_roles.py test -o /tmp/job-xml jobs.yaml
```

Az XML-ben a `CLEAR_BUILD_CACHE` alatt legyen `<role>release-operators</role>`;
a `RUN_TESTS` típusa maradjon `hudson.model.BooleanParameterDefinition`.
Ezután a teszt Jenkinshez tartozó JJB-konfigurációval töltsd fel a jobot:

```shell
python3 jjb/jenkins_jobs_with_roles.py --conf jenkins_jobs.ini update jobs.yaml example-build
```

### `raw` YAML a sima `jenkins-jobs` paranccsal

**A sima `jenkins-jobs` nem dolgozza fel a `role:` kulcsot.** Ha nem akarsz
adaptert használni, a job `parameters:` listájában cseréld le a védeni kívánt
`bool` blokkot erre:

```yaml
parameters:
  - raw:
      xml: |
        <io.jenkins.plugins.protectedbuildparameters.AdminOnlyBooleanParameterDefinition plugin="jenkins-parameter-by-role">
          <name>CLEAR_BUILD_CACHE</name>
          <description>Clear the build cache.</description>
          <defaultValue>false</defaultValue>
          <role>release-operators</role>
        </io.jenkins.plugins.protectedbuildparameters.AdminOnlyBooleanParameterDefinition>
```

A többi paramétert hagyd változatlanul. Ha csak adminoknak szánod ezt a mezőt,
hagyd el az XML-ből a `<role>` elemet. JJB-vel kezelt job esetén a védelemnek
a YAML-ban is szerepelnie kell, különben a következő `update` felülírhatja a
Jenkins felületén kézzel mentett beállítást.

## Ellenőrzés

Nyisd meg a **Build with Parameters** oldalt először adminként vagy a
`release-operators` csoport tagjaként, majd olyan felhasználóként, aki
indíthatja a jobot, de nem tagja a csoportnak. Az első esetben a mező
szerkeszthető; a másodikban nem látszik, és a build `false` értéket kap.
A Pipeline mindkét esetben `params.CLEAR_BUILD_CACHE` néven éri el az értéket.

## Hatókör

A plugin az indítóűrlapon rejti el a mezőt, és sorba állításkor védi a
felülírást. Nem titokkezelő: a paraméterek értékei megjelenhetnek a build
előzményeiben, az API-ban vagy a naplóban. A job konfigurációjának, a
Jenkinsfile-nak vagy a buildben futó kódnak a módosítását a meglévő
Jenkins-jogosultságokkal kell korlátozni.
