# فاحص الروت 1.1.0 · RootCheck

[تنزيل APK · Download APK](https://github.com/m4j3dr/HideFuse0x1-Diagnostics/releases/download/apps-v1.1.0/RootCheck-1.1.0.apk) · [ملاحظات الإصدار · Release notes](https://github.com/m4j3dr/HideFuse0x1-Diagnostics/releases/tag/apps-v1.1.0) · [SHA-256](SHA256SUMS) · [MIT](../LICENSE)

## العربية

يجمع الإصدار 1.1.0 فحص الروت والفيوز في تطبيق واحد بواجهة عربية لأندرويد 9 فأحدث. يمكنك تثبيته مباشرة فوق فاحص الروت 1.0.1. إذا ثبّتّ تطبيق الفيوز المستقل سابقًا، يمكنك حذفه يدويًا بعد التحديث. إضافة التشخيص اختيارية.

1. افتح التطبيق للاطلاع على معلومات الإقلاع ووضع SELinux والتخزين دون روت. اختر الفحص المعمّق ووافق على طلب الروت إن أردت قراءة معلومات إضافية. تظهر نتيجة صلاحية الروت منفصلة عن حالة فحص الإضافات.
2. اضغط **فحص الفيوز** لمقارنة قراءات مؤشر ضمان Knox. قد تتوفر قراءتان في الفحص العادي وحتى ست في الفحص المعمّق. يبيّن التطبيق أي قراءات متعارضة أو غير متاحة. لا يمكن تأكيد حالة الفيوز المادي أو إعادة ضبطه من هذه البيانات.
3. افتح **التعارضات** لمراجعة الأدلة والتوصيات. يفحص التطبيق حتى 128 مجلد إضافة، ويقارن الملفات والإعدادات والخدمات. يمكنك اختيار سجل نصّي لتحليله محليًا. التنبيه وحده لا يثبت سبب العطل.
4. اضغط **التقرير** لنسخ النتائج أو حفظها بصيغة TXT أو PDF. راجع معلومات الجهاز قبل المشاركة. تُستبعد معرّفات الإضافات افتراضيًا، ولا يتضمن التقرير نص السجل أو مسارات الملفات أو قيم إعدادات الإضافات.

لا يطلب التطبيق إذن الإنترنت ولا يغيّر خصائص النظام أو حالة الإضافات. يعرض قسم **سلامة Google Play** توفّر مكوّنات Google ويرشدك إلى التحقق الرسمي في المتجر. لا يُصدر التطبيق حكمًا على سلامة الجهاز.

## English

RootCheck 1.1.0 combines root and Knox diagnostics in one Arabic-language app for Android 9 or later. Install it over RootCheck 1.0.1. If you previously installed the separate fuse app, you can remove it manually after updating. The shell module is optional.

1. Open the app for basic boot, SELinux and storage information without root. Choose and approve a deep scan for more details. The app reports root access separately from module scan completion.
2. Tap **فحص الفيوز** to compare Knox Warranty Bit readings. A basic scan can display two readings and a deep scan up to six. Missing and conflicting readings are identified. Software readings cannot certify or reset the physical eFuse.
3. Open **التعارضات** to review evidence and recommendations. The app checks up to 128 module directories and compares files, settings and service definitions. You can select a text log for local analysis. A warning alone does not establish the cause of a problem.
4. Tap **التقرير** to copy the results or save a TXT or PDF report. Review device details before sharing. Reports omit module IDs by default and exclude raw log text, file paths and module setting values.

RootCheck requests no internet permission and leaves system properties and module state unchanged. **سلامة Google Play** checks the availability of Google components and directs you to the official check in the Play Store. RootCheck does not issue an integrity verdict.

## بناء التطبيق · Build RootCheck

شغّل الأوامر من جذر المستودع على لينكس. اختُبر البناء باستخدام Bash وOpenJDK 21 وAndroid SDK Platform 35 وBuild Tools 35.0.0 وInfo-ZIP. حدّد مسار حزمة التطوير في `ANDROID_HOME`. لا يتطلب بناء التطبيق Gradle أو تنزيل مكتبات إضافية.

Run from the repository root on Linux. The tested setup uses Bash, OpenJDK 21, Android SDK Platform 35, Build Tools 35.0.0, Info-ZIP and coreutils. Set `ANDROID_HOME` to your installed SDK. The build uses the SDK directly and needs no network connection.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
bash apps/build.sh
```

| المصدر · Source | معرّف التطبيق · Application ID | ناتج البناء · Unsigned APK |
| --- | --- | --- |
| [RootCheck](RootCheck/app/src/dev/majed/rootcheck) | `dev.majed.rootcheck` | `apps/RootCheck/out/RootCheck-unsigned.apk` |

لإنتاج نسخة محلية موقّعة، مرّر مسار مفتاحك والاسم المستعار. يطلب برنامج التوقيع كلمة المرور تفاعليًا. احتفظ بالمفتاح خارج المستودع. لا يمكن تثبيت نسخة موقّعة بمفتاح مختلف كتحديث مباشر للنسخة المنشورة.

To produce an installable local build, supply your own keystore path and alias. The signer prompts for the password. Keep your keystore outside the repository. An APK signed with a different key cannot update an installed release in place.

```bash
bash apps/build.sh --sign "$HOME/diagnostics.p12" diagnostics
```

## التحقق من المصدر · Verify the release

نزّل ملف `RootCheck-1.1.0.apk` إلى مجلد التنزيلات، ثم ابنِ التطبيق من المصدر. يتحقق السكربت من بصمة الملف المنشور ويقارن محتويات الحزمتين، بما فيها ملفات التنفيذ والموارد وملف تعريف التطبيق. يستثني سجلات التوقيع واختلافات تغليف ZIP.

Save `RootCheck-1.1.0.apk` in your Downloads directory and build the unsigned APK first. The verifier checks the published SHA-256 digest, then compares every application entry, including the manifest, DEX and resources. It excludes signing records and ZIP packaging differences. Use the tested toolchain for byte comparisons.

```bash
python3 apps/verify.py "$HOME/Downloads"
```

## الاختبارات · Tests

تستخدم الاختبارات بيانات محاكاة. لا تحتاج إلى هاتف أو صلاحيات الروت. تشمل قراءة القيم المتعارضة ورفض الإذن والتحقق من ملفات الإضافات وخصوصية التقرير. تُختبر الواجهة واستخراج التقارير باستخدام Robolectric، مع أداة روت وهمية.

The first command runs offline parsing, access and module metadata checks. The optional UI suite runs against Android API 35 with simulated data. It tests consent, rotation, small displays, redaction and export. No phone or live root access is required.

```bash
bash apps/test.sh
```

للاختبارات الإضافية شغّل أوامر البناء أولًا. ينزّل الأمر الأول مكتبات الاختبار من Google وMaven Central ويتحقق من بصماتها المحفوظة في [ملف الاعتماديات](ui-deps.lock). هذه المكتبات مخصّصة للاختبارات فقط.

After building, use the following commands for UI tests. The first fetches test dependencies from Google and Maven Central and checks the pinned SHA-256 values. To reuse downloaded JAR and AAR files, pass `--offline DIRECTORY`. These dependencies stay outside the APK.

```bash
python3 apps/test_deps.py
bash apps/test.sh --ui
```

[دليل توقيع أندرويد · Android app signing](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)
