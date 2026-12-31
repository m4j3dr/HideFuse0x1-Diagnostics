# فاحص الفيوز وفاحص الروت · Android apps

[تنزيل التطبيقين · Download both APKs](https://github.com/m4j3dr/HideFuse0x1-Diagnostics/releases/tag/apps-v1.0.1) · [MIT](../LICENSE) · [SHA-256](SHA256SUMS)

## العربية

**تحديث فاحص الروت 1.0.1** — إذا منح مدير الروت الإذن ثم تعذّر إكمال فحص الإضافات، يعرض التطبيق نتيجة التحقق من الروت منفصلة عن حالة الفحص. يبيّن رمز التشخيص الفرق بين تعذّر تشغيل الأداة ورفض الإذن وانتهاء المهلة. ما زال فاحص الفيوز على الإصدار 1.0.0.

التطبيقان مستقلان بواجهات عربية، ويعملان من أندرويد 9 فصاعدًا. اختر التطبيق الذي تحتاجه. لا تحتاج إلى تثبيت إضافة التشخيص لتشغيل أي منهما.

| التطبيق | ما الذي يعرضه؟ | التقرير |
| --- | --- | --- |
| [فاحص الفيوز](FuseCheck/app) | يقارن قراءات مؤشر ضمان Knox المتاحة ويبيّن القيم المتعارضة أو غير المتاحة. | نسخ النتيجة إلى الحافظة ودليل التحقق اليدوي |
| [فاحص الروت](RootCheck/app) | يفحص الوصول إلى الروت ووضع SELinux والإقلاع والتخزين وملفات تعريف الإضافات. | نسخ التقرير أو حفظه بصيغة TXT أو PDF |

يبدأ كل تطبيق بفحص عادي. لا يطلب صلاحية الروت حتى تختار الفحص المعمّق وتوافق عليه. يمكنك رفض الطلب ومتابعة استخدام المعلومات العادية. لا يغيّر أي من التطبيقين خصائص النظام أو حالة الإضافات.

- **الفيوز** يعرض التطبيق ما يبلّغ عنه النظام. قد تتأثر النتيجة بتعديلات الجهاز. لا يستطيع التطبيق تأكيد حالة الفيوز المادي أو إعادة ضبطه.
- **الروت** يفحص التطبيق حتى ١٢٨ مجلد إضافة. ظهور تنبيه بجانب إضافة يعني أن الفحص وجد أمرًا يستحق المراجعة، ولا يثبت أنها سبب العطل.
- **الخصوصية** لا يطلب التطبيقان إذن الإنترنت. قد يتضمن التقرير طراز الجهاز وإصدار النظام. يستبعد فاحص الروت معرّفات الإضافات افتراضيًا. راجع ما تنسخه أو تحفظه قبل مشاركته.

## English

**RootCheck 1.0.1** — If root access is confirmed and the module scan stops early, the app reports the two outcomes separately. Diagnostic codes distinguish launch errors, denied requests and timeouts. FuseCheck remains at 1.0.0.

These standalone apps have Arabic interfaces and support Android 9 or later. Install either APK directly. The shell module is optional.

| App | Purpose | Reports |
| --- | --- | --- |
| [FuseCheck](FuseCheck/app) | Compares the Knox Warranty Bit readings available to Android and flags missing or conflicting values. | Clipboard summary and a manual verification guide |
| [RootCheck](RootCheck/app) | Checks root access, SELinux, boot status, storage and module metadata. | Copy text or export TXT and PDF |

Both start with an ordinary check. Each requests root only after you choose and confirm a deep scan. You can decline and continue with basic information. Neither app changes system properties or enables or disables modules.

- **FuseCheck** reads software values. System modifications may affect them. The app cannot certify or reset the physical eFuse.
- **RootCheck** inspects up to 128 module directories. A flagged entry merits review and does not establish the cause of a fault.
- **Privacy** Neither manifest requests internet access. Reports can include the device model and Android version. RootCheck omits module IDs by default. Review reports before sharing them.

## بناء التطبيقين · Build both apps

شغّل الأوامر من جذر المستودع على لينكس. اختُبر البناء باستخدام Bash وOpenJDK 21 وAndroid SDK Platform 35 وBuild Tools 35.0.0 وInfo-ZIP. حدّد مسار حزمة التطوير في `ANDROID_HOME`. لا يتطلب بناء التطبيقين Gradle أو تنزيل مكتبات إضافية.

Run from the repository root on Linux. The tested setup uses Bash, OpenJDK 21, Android SDK Platform 35, Build Tools 35.0.0, Info-ZIP and coreutils. Set `ANDROID_HOME` to your installed SDK. The build uses the SDK directly and needs no network connection.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
bash apps/build.sh
```

| المصدر · Source | معرّف التطبيق · Application ID | ناتج البناء · Unsigned APK |
| --- | --- | --- |
| [FuseCheck](FuseCheck/app/src/dev/majed/fusecheck) | `dev.majed.fusecheck` | `apps/FuseCheck/out/FuseCheck-unsigned.apk` |
| [RootCheck](RootCheck/app/src/dev/majed/rootcheck) | `dev.majed.rootcheck` | `apps/RootCheck/out/RootCheck-unsigned.apk` |

لإنتاج نسخة محلية موقّعة، مرّر مسار مفتاحك والاسم المستعار. يطلب برنامج التوقيع كلمة المرور تفاعليًا. احتفظ بالمفتاح خارج المستودع. لا يمكن تثبيت نسخة موقّعة بمفتاح مختلف كتحديث مباشر للنسخة المنشورة.

To produce installable local builds, supply your own keystore path and alias. The signer prompts for the password. Keep your keystore outside the repository. An APK signed with a different key cannot update an installed release in place.

```bash
bash apps/build.sh --sign "$HOME/diagnostics.p12" diagnostics
```

## التحقق من المصدر · Verify the release

ضع النسختين المنشورتين في مجلد واحد بعد تنزيلهما. أعد البناء أولًا. يتحقق السكربت من بصمة كل ملف منشور ثم يقارن ملفات التنفيذ والموارد وملف تعريف التطبيق داخل كل حزمة، مع استبعاد سجلات التوقيع.

Download both original APKs into one directory and build the unsigned APKs first. The verifier checks the published SHA-256 digests, then compares every application entry, including the manifest, DEX and resources. It excludes signing records and ZIP packaging differences. Use the tested toolchain for byte comparisons.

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

After building, use the following commands for UI tests. The first fetches test dependencies from Google and Maven Central and checks the pinned SHA-256 values. To reuse downloaded JAR and AAR files, pass `--offline DIRECTORY`. These dependencies stay outside the APKs.

```bash
python3 apps/test_deps.py
bash apps/test.sh --ui
```

[دليل توقيع أندرويد · Android app signing](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)
