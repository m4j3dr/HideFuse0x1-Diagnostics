# HideFuse0x1 Diagnostics

**فاحص الفيوز وفاحص الروت وإضافة التشخيص** · [MIT](LICENSE)

ثلاث أدوات مفتوحة المصدر لفحص أندرويد. يمكنك تثبيت كل تطبيق على حدة. تعمل الفحوص العادية دون روت، ويطلب الفحص المعمّق إذنك قبل البدء.

Three open-source Android diagnostic tools. Each app runs independently and asks for consent before requesting root for a deep scan.

| الأداة · Tool | التنزيل · Download | المصدر · Source |
| --- | --- | --- |
| فاحص الفيوز · FuseCheck | [FuseCheck-1.0.0.apk](https://github.com/m4j3dr/HideFuse0x1-Diagnostics/releases/download/apps-v1.0.0/FuseCheck-1.0.0.apk) | [Java](apps/FuseCheck/app) |
| فاحص الروت · RootCheck | [RootCheck-1.0.0.apk](https://github.com/m4j3dr/HideFuse0x1-Diagnostics/releases/download/apps-v1.0.0/RootCheck-1.0.0.apk) | [Java + Shell](apps/RootCheck/app) |
| إضافة التشخيص · Shell module | [HideFuse0x1-Diagnostics-v1.0.0.zip](./dist/HideFuse0x1-Diagnostics-v1.0.0.zip?raw=1) | [Shell](action.sh) |

[دليل التطبيقين والبناء · App guide and build](apps/README.md) · [بصمات التطبيقين · SHA-256](apps/SHA256SUMS) · [Releases](https://github.com/m4j3dr/HideFuse0x1-Diagnostics/releases)

## تطبيقات أندرويد · Android apps

| فاحص الفيوز · FuseCheck | فاحص الروت · RootCheck |
| :---: | :---: |
| <img src="apps/screens/FuseCheck.png" width="296" alt="فاحص الفيوز يعرض تعارضًا بين قراءتين"> | <img src="apps/screens/RootCheck.png" width="296" alt="فاحص الروت يعرض نتائج الفحص المعمّق"> |
| يقارن مؤشرات ضمان Knox وينبّهك عند تعارضها. | يفحص صلاحية الروت والإضافات ويدعم تقارير PDF وTXT. |
| Compares Knox readings and flags conflicts. | Reviews root access and module metadata, with PDF and TXT export. |

الواجهتان بالعربية، وتتطلبان أندرويد 9 أو أحدث. تعرض الصور بيانات اختبار محاكية. لا تثبت القراءات البرمجية حالة الفيوز المادي. راجع التقرير قبل مشاركته.

Both apps have Arabic interfaces and require Android 9 or newer. Screenshots show simulated data. Software readings cannot certify the physical eFuse. Review reports before sharing.

---

## إضافة التشخيص · Shell module

[العربية](#arabic) · [English](#english) · **v1.0.0**

<a id="arabic"></a>

## العربية

تعرض الأداة ما يبلّغ عنه أندرويد بشأن الإقلاع ومؤشر ضمان Knox ووضع SELinux. تعمل عند الطلب، وتعرض النتائج على الشاشة دون تغيير خصائص النظام أو إخفاء الروت أو تشغيل خدمة في الخلفية.

**كيف تقرأ النتيجة؟** إذا ظهر `6/7`، فهذا يعني أن ست قراءات توفّرت وأن واحدة تعذّرت. قد يحدث هذا على جهاز لا يوفّر مؤشر Knox. حتى مع ظهور `7/7`، لا يمكن للتقرير إثبات سلامة الجهاز أو حالة الفيوز المادي. توضّح [سامسونج](https://docs.samsungknox.com/admin/fundamentals/kbas/kba-360039680233/) أن فيوز Knox يُبرمج مرة واحدة.

### التشغيل

- **من مدير الإضافات** حمّل حزمة التشخيص من الرابط أعلاه. اخترها في Magisk أو KernelSU إذا كان المدير يدعم زر **الإجراء (Action)**، واتبع تعليماته ثم اضغط الزر. يتبع التقرير لغة الجهاز ويستخدم الإنجليزية للغات الأخرى.
- **من Termux** افتح مجلد المصدر أو فكّ حزمة التشخيص في مجلد منفصل ونفّذ الأمر التالي. لا يطلب السكربت صلاحيات الروت، وقد يقيّد النظام بعض القراءات.

```sh
sh action.sh --ar
```

### ما الذي يقرأه؟

- إصدار أندرويد وتاريخ تصحيح الأمان.
- مؤشر ضمان Knox وحالة الإقلاع المتحقّق منه وحالة الجهاز في VBMeta ومؤشر قفل التفليش.
- وضع SELinux.

يعرض التقرير القيم كما قرأها. تظهر عبارة **غير متاح** إذا مُنعت القراءة أو غابت القيمة أو كان تنسيقها غير متوقع. لا يتصل السكربت بالإنترنت ولا يكتب ملف تقرير تلقائيًا. لحفظ نسخة خاصة في مجلد Termux الشخصي، استخدم أمر الحفظ أدناه.

```sh
(umask 077 && sh action.sh --ar > "$HOME/HideFuse-AR-$(date +%Y%m%d-%H%M%S)-report.txt")
```

**هذه نسخة تشخيص مستقلة.** لها معرّف خاص بها، ولا تستبدل أي إضافة سابقة أو تعكس تغييراتها. قد تتأثر القراءات بتعديلات أخرى على النظام.

---

<a id="english"></a>

## English

HideFuse0x1 Diagnostics shows the boot, Knox warranty and SELinux values Android reports. It runs on demand and prints results to the console. It makes no changes to system properties, conceals no root activity and runs no background service.

**How to read the result** — A count of `6/7` means six readings were available and one was unavailable. For example, a phone may expose no Knox field. Even `7/7` cannot establish device integrity or the physical fuse state. [Samsung](https://docs.samsungknox.com/admin/fundamentals/kbas/kba-360039680233/) describes the Knox eFuse as a one-time programmable component.

### Run a report

- **Module manager** — Download the diagnostics ZIP using the link above. Select it in a version of Magisk or KernelSU that supports **Action**. Follow the manager’s prompts, then tap **Action**. The report uses Arabic on Arabic devices and English otherwise.
- **Termux** — Open the source directory or extract the module ZIP into a separate folder and run the command below there. The script does not request root. Android may restrict access to individual readings.

```sh
sh action.sh --en
```

### What the report reads

- Android version and security patch date.
- Knox Warranty Bit, Verified Boot state, VBMeta device state and flash lock flag.
- SELinux mode.

The report shows raw values. An empty, inaccessible or unexpected value appears as **Unavailable**. The script makes no network requests and saves no report automatically. To save a private copy in your Termux home directory, run the following command.

```sh
(umask 077 && sh action.sh --en > "$HOME/HideFuse-EN-$(date +%Y%m%d-%H%M%S)-report.txt")
```

**This is a standalone diagnostic module.** It has its own ID and leaves any previous module and its changes in place. Other system modifications may affect what Android reports.

---

## البناء والتحقق · Build and verification

استخدم حزمة الإضافة الموجودة في `dist/` للتثبيت. أرشيف المصدر الذي ينشئه GitHub مخصّص للتطوير. يتطلب البناء أدوات سطر الأوامر المعتادة وInfo-ZIP. لاختبار المشروع على لينكس استخدم Python 3.

Use the module ZIP in `dist/` for installation. GitHub’s source archive is for development. Building requires standard shell utilities and Info-ZIP. The Linux host tests use Python 3 and simulated Android readings.

```sh
sh build.sh
python3 -m unittest discover -s tests -v
```

**SHA-256** · `HideFuse0x1-Diagnostics-v1.0.0.zip`

```text
a6a5dc2ae35552804080b12861deec441f9332cd11e9135015eb3f7598015188
```

اختُبرت مخرجات التقرير وتطابق الحزمة مع المصدر في بيئة محاكاة. لم يُختبر التثبيت على هاتف فعلي.

The tests check simulated report output and package reproducibility. Installation on a physical phone has yet to be verified.

[Magisk](https://topjohnwu.github.io/Magisk/guides.html) · [KernelSU](https://kernelsu.org/guide/module.html) · [MIT License](LICENSE) © 2026 m4j3dr
