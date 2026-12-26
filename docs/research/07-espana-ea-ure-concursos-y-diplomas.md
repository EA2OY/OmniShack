# 07 — Ecosistema de Radioafición en España (EA: URE, FEDI-EA / EURAO y Clubes Autonómicos)

Investigación verificada de los concursos oficiales y autonómicos, diplomas permanentes españoles (**URE** y **FEDI-EA / EURAO**), programas `*OTA` en España y plataformas clave utilizadas por operadores EA.

> **Corrección crítica verificada:** En el ecosistema oficial español (**ACRACB / GDURE**), **`DEFE`** es el **Diploma Estaciones de Ferrocarril de España** (`acracb.org/defe/`). Los **Faros de España** corresponden al **`FEA`** (`ea5ol.net/fea/`, gestionado por EA5OL), junto a los internacionales **ARLHS** e **ILLW**.

---

## 1. Reglas del Robot Oficial de `concursos.ure.es/logs/`

* **No admite envíos por correo electrónico:** Subida obligatoria vía portal web.
* **Todos los concursos HF de URE:** formato **Cabrillo** obligatorio (ej. `CONTEST: EARTTY`, `EAPSK63`, `CME`).
* **Todos los concursos V-UHF de URE:** formato **EDI (REG1TEST)** obligatorio, **1 fichero independiente por cada banda**.
* **ADIF (`.adi` / `.adif`):** Se utiliza en **GDURE** (`diplomas.ure.es`, máx. 10 MB) y **QDURE** (`qsl.ure.es`), **no** en el robot de concursos URE.
* El robot valida la estructura, envía acuse por email y emite informes de errores (**UBN**).

---

## 2. Concursos Oficiales URE y Nacionales Populares (Plantillas JSON/UDC a Incluir)

| Concurso | Fecha habitual / Org. | Bandas y Modos | Intercambio exacto | Multiplicadores | Formato Robot |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **S.M. El Rey de España (CW)** | 3.er fin de sem. **mayo** · URE | 160–10 m · **CW** | **EA:** `RST` + provincia (`599 M`) · **`EF0F`:** `RST SMR` · **DX:** `RST` + serie `001` | Por banda: 52 provincias EA + entidades EADX100 (excl. EA/6/8/9) + `EF0F` (`SMR`). *(EA–EA: 2 pts; DX: 1 pt)* | **Cabrillo** |
| **S.M. El Rey de España (SSB)** | 4.º fin de sem. **junio** · URE | 160–10 m · **SSB** | **EA:** `RS` + provincia (`59 M`) · **`EF0F`:** `RS SMR` · **DX:** `RS` + serie `001` | Idéntico a CW | **Cabrillo** |
| **Nacional de Telegrafía (CNCW)** | 3.er fin de sem. **julio** · URE | 80–10 m *(160 m s/ed.)* · **CW** | **EA:** `RST` + provincia · **`EA4URE`:** `RST HQ` · **Socios ext.:** `RST SU` | Por banda: 51 provincias (sin la propia) + 8 distritos + `EA4URE` (`HQ`) + `SU` | **Cabrillo** |
| **Concurso EA RTTY** | 1.er fin de sem. **abril** · URE | 80–10 m · **RTTY** | **EA:** `RSQ/RST` + provincia · **`EA4URE`:** `HQ` · **DX:** serie `001` | Por banda: EADX100 + provincias EA + `EA4URE` + áreas W/K, VE, JA, VK | **Cabrillo** (`EARTTY`) |
| **Concurso EA PSK63** | 2.º fin de sem. **marzo** · URE | 80–10 m · **PSK63** | **EA:** `RSQ` + provincia · **`EA4URE`:** `HQ` · **DX:** serie `001` | Igual que EA RTTY | **Cabrillo** (`EAPSK63`) |
| **Municipios de España (CME)** | Mediados **agosto** · URE | 80–10 m · **SSB** | **EA:** `RS` + **código DME 5 dígitos** (`59 28079`) · **DX:** serie `001` | Por banda: cada **código DME** diferente *(endoso automático en GDURE)* | **Cabrillo** (`CME`) |
| **Campeonato / Trofeo V-UHF URE** *(Combinado, Invierno, Segovia, QSL, Atlántico, Sant Sadurní, Costa del Sol)* | Circuito anual · URE | 144, 432, 1296 MHz+ · **CW/SSB/FM** | `RS(T)` + serie `001` + **WW Locator 6 car.** (`IN80AA`) | Pruebas nacionales URE: **Locators de 4 car.** por banda (`1 pt/km × locators`). En IARU R1: `1 pt/km` por banda | **EDI REG1TEST** *(1 fichero/banda)* |
| **Trofeo IARU Región 1 (50 MHz / VHF / UHF-SHF)** | Jun / Sept / Oct · IARU R1 / URE | 50, 144, 432, 1296 MHz+ · **CW/SSB/Mixto** | `RS(T)` + serie `001` + **WW Locator 6 car.** | Normativa IARU R1 (`1 pt/km` por banda) | **EDI REG1TEST** |
| **Concurso EA QRP CW** | 3.er fin de sem. **abril** · `eaqrp.com` | 80–10 m QRP · **CW** (≤5 W) | `RST` + categoría potencia (`A` <1W, `B` 1–5W, `C` homebrew) + `M` socio | Por banda: socios EA-QRP + DXCC (EA/6/8/9 agrupados) | **Cabrillo** |
| **Concurs Comarques Catalanes** | Septiembre · ARCAT (`comarques.cat`) | HF / V-UHF · **CW/SSB/FM** | **EA3:** `RS(T)` + Comarca + Locator · **EA:** Prov. + Loc · **DX:** Loc | Comarcas / provincias / países según categoría | **Cabrillo 2.0** |
| **Trofeo Naranja** | Anual · URE Valencia (`urevalencia.es`) | HF | `RST` + matrícula provincial (`V`, `A`, `CS`…) | Provincias + distritos EA | **Cabrillo** |
| **Concurso Nacional de Fonía (EA7RCS)** | Enero · Radio Club Sevilla (**FEDI-EA**) (`radioclubsevilla.com`) | 80–10 m · **SSB** | `RS` + matrícula provincial | 52 provincias + 9 distritos EA | **Cabrillo** |
| **EANET Sprint Contest** | 1 de **noviembre** (4 h) · **FEDI-EA / EURAO** (`fediea.org`) | HF · **CW / SSB / Digitales** | Intercambio ágil entre radioclubes y estaciones individuales (miembros/amigos FEDI-EA/EURAO) | Radioclubes participantes y categorías miembro/amigo | **Cabrillo / ADIF** |

*(También muy populares como actividades conmemorativas: **Día de Andalucía 28F** `diadeandalucia.ure.es`, **Día de la C. Valenciana 9 d'Octubre** y convocatorias territoriales EA2 País Vasco/Navarra).*

---

## 2b. Ecosistema FEDI-EA (`fediea.org`) y EURAO (`eurao.org`)

La **Federación Digital EA (FEDI-EA)** —primera federación de asociaciones de radioaficionados de España y miembro promotor fundador de **EURAO**— aporta servicios, diplomas y actividades clave que **OmniShack** soportará de forma nativa:

| Servicio / Actividad | Web oficial | Descripción y soporte a integrar en OmniShack |
| :--- | :--- | :--- |
| **EuroBureauQSL** *(Oficina EA/Andorra: `EA3RKF`, Sabadell)* | `eurobureauqsl.org` · `fediea.org` | Red internacional alternativa al Bureau IARU impulsada por EURAO/FEDI-EA. **En OmniShack:** marcar QSOs para envío vía **EuroBureauQSL** (junto a URE Bureau / QDURE), seguimiento de tarjetas recibidas y progreso del **Diploma EuroBureauQSL** (Básico, Bronce, Plata, Oro). |
| **Diploma EANET (Radio Clubs del Mundo)** | `fediea.org` | Diploma permanente internacional enfocado a contactar radioclubes registrados, orientado a confirmación electrónica (eQSL/log web) con descarga gratuita. **En OmniShack:** contador/etiqueta `EANET` en `qso_awards`. |
| **EANET Sprint Contest** | `fediea.org` · `eurao.org` | Concurso rápido internacional (4 horas, tradicionalmente 1 de noviembre). **En OmniShack:** plantilla JSON de concurso con exportación **Cabrillo / ADIF**. |
| **Concurso Nacional de Fonía (CNF)** | `fediea.org` · `radioclubsevilla.com` | Organizado por Radio Club Sevilla (`EA7RCS`, miembro de FEDI-EA) cada enero en SSB HF. **En OmniShack:** plantilla de concurso con las 52 provincias + 9 distritos EA. |
| **EUDOTA y Eventos EURAO / FEDI-EA** | `fediea.org` · `eurao.org` | **EUDOTA** (*EUrope Day On The Air*, ~9 de mayo), aniversarios EURAO/FEDI-EA (series `AO…`), Día Mundial de la Radio y activaciones de asociaciones miembro. **En OmniShack:** soporte en operaciones/eventos especiales y calendario de actividades. |

---

## 3. Diplomas Permanentes Españoles y Reglas Exactas de Activación (Para Asistente GPS/Log)

| Diploma | Gestor / Web | Formato Ref. | Regla Distancia / Ubicación | Mínimos Activación / Plazo | Subida Logs |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **GDURE** | URE · `diplomas.ure.es` | Plataforma integradora | N/A | Centraliza DME, TPEA, Diploma España, EADX100 y cruza colaboradores | ADIF (≤10 MB) + LoTW + endosos auto |
| **DME** *(Municipios)* | URE (GDURE) | **5 dígitos INE** (`28079`) | Dentro del término municipal | Habitual **≥1 hora** en el aire para validez expedicionaria | ADIF en GDURE + endoso vía CME/DVGE/DCE/DEFE/DMVE/DEE |
| **DVGE / VGE** *(Vértices Geodésicos)* | Radio Club Henares (`radioclubhenares.org`) | `VG` + prov. + n.º (`VGMA-001`) | **≤ 200 m** del vértice | **1 hora O 100 QSOs** (máx. 2 refs/día) · **Plazo máx. 10 días** | ADIF en `radioclubhenares.org` (cruza con GDURE) |
| **DCE** *(Castillos)* | ACRACB (`acracb.org`) | `C` + prov. + `-NNN` (`CM-001`) | **≤ 250 m** del castillo | **125 QSOs y 1,5 h** (≥15 QSOs en CW/MGM para esos modos) | ADIF en `acracb.org` (cruza con GDURE/DME) |
| **DMVE** *(Monumentos y Vestigios)* | ACRACB (`acracb.org`) | `MV` + prov. + `-NNN` (`MVA-001`) | **≤ 250 m** del monumento | **125 QSOs y 1,5 h** (≥15 QSOs CW/MGM) | ADIF en `acracb.org` (cruza con GDURE/DME) |
| **DEFE** *(Estaciones Ferrocarril)* | ACRACB (`acracb.org/defe/`) | Código catálogo `acracb.org/defe/` | Portable en inmediaciones de la estación/apeadero | Cazador desde 25 refs (PDF gratis); endoso DME | ADIF en `acracb.org/defe/` |
| **FEA** *(Faros de España)* | EA5OL (`ea5ol.net/fea/`) | Listado oficial PDF `ea5ol.net/fea/` | Inmediaciones del faro catalogado | Consultar PDF vigente en `ea5ol.net/fea/` | Listados al manager `EA5OL` |
| **DEE** *(Ermitas)* | URE La Ribera / GDURE | `E` + prov. + `-NNN(N)` | Portable/móvil en ermita (sin cross-band/mode) | Cazador EA: ≥35 ermitas en ≥10 CCAA (≥1 Navarra) | ADIF vía GDURE / organización |
| **TPEA** *(52 Provincias)* | URE (GDURE) | 52 provincias (incl. Ceuta/Melilla) | Desde misma provincia (portables sí; móviles no) | Desde 01/03/1979 (incl. 5BTPEA, V-UHF, Sat) | ADIF / LoTW en GDURE |
| **Diploma España** | URE (GDURE) | Distritos `EA1`–`EA9` | Sin repetidores ni mezclar HF/V-U-SHF | EA HF: 90 est., 9 dist., ≥4 bandas/dist., ≥35 prov. | GDURE |
| **DIE / DIEI** *(Islas Marítimas/Interiores)* | URE Cullera / EA5OL (`ea5ol.net`) | Directorio oficial PDF | Islas marítimas e interiores (ríos/lagos/embalses) | EA: 25 islas (DX según zona WAZ: 8–20 islas) | `ea5ol.net` |

---

## 4. Programas Internacionales `*OTA` muy Activos en España

| Programa | Web | Ref. EA | Regla GPS / Distancia | Mínimo QSOs y Plazo | ADIF / Subida |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **POTA España** | `pota.app` | `ES-xxxx` | Dentro de límites del parque | **10 QSOs** (mismo día UTC); admite N-fers y P2P | `MY_POTA_REF` + `MY_SIG=POTA` (`CALL@ES-xxxx-YYYYMMDD.adi`) |
| **LLOTA España** | `llota.app` | `LLES-xxxx` | **≤ 200 m** de orilla (acceso público) o `/MM` en agua | **10 QSOs** (mismo día UTC); L2L | `<MY_SIG:5>LLOTA`, `<MY_SIG_INFO>LLES-xxxx` + API `/api/public/spots` |
| **SOTA España** | `sota.org.uk` | `EA1/XX-NNN` .. `EA9` | **≤ 25 m verticales** bajo cima; acceso no motorizado | **4 QSOs** con estaciones distintas | ADIF o SOTA CSV v2 en `sotadata.org.uk` |
| **WWFF España** | `wwff.co` | `EAFF-xxxx` | Dentro de límites del espacio natural | **44 QSOs** y **≥2 h** · Plazo máx. 1 mes | ADIF al coordinador EAFF (`CALL@EAFF-xxxx YYYYMMDD.adi`) |
| **WCA España** | `wcagroup.org` | `EA-xxxxx` | **≤ 1.000 m** del castillo (saludo `"11"`) | Muy combinado con **DCE** (1 log vale para ambos) | ADIF a WCA / vía DCE-ACRACB |
| **WWBOTA / EABOTA** | `wwbota.net` · `eabota.es` | `B/EA-xxxx` | **≤ 500 m** del búnker (prohibido QTH habitual) | **25 QSOs**, aviso previo obligatorio, **sin repetidores ni VoIP** · **Plazo máx. 24 h** | ADIF en plataforma WWBOTA/EABOTA (`MY_SIG=WWBOTA`, `MY_SIG_INFO=B/EA-xxxx`) |

---

## 5. Plataformas, Clústeres y Servicios EA Imprescindibles

* **DXFun Cluster (`dxfuncluster.com` / Telnet `dxfun.com:8000`):** Creado por **EA3EXV** y **EC4DX**; clúster de referencia en España con soporte excelente de referencias EA/DME/WCA.
* **Nodo DXSpider `EA4URE-5`:** Nodo oficial de la URE (junto a `EA4URE` como estación HQ multiplicadora).
* **GDURE (`diplomas.ure.es`) y Robot Concursos (`concursos.ure.es/logs/`):** Centros neurálgicos de diplomas y concursos en España.
* **QDURE (`qsl.ure.es`):** Servicio online de URE donde subes un **ADIF** para imprimir, clasificar y depositar QSLs físicas automáticamente en el Bureau URE → añadir botón **"Exportar ADIF para QDURE"** en el gestor QSL de nuestra app.
* **Portales y asociaciones de referencia:** **EA1URO** (`ea1uro.com`), **ACRACB** (`acracb.org`), **Radio Club Henares** (`radioclubhenares.org`), **EA5OL** (`ea5ol.net`), **Radioclub Quijotes** (`radioclubquijotes.org`), **ARCAT** (`comarques.cat`).
