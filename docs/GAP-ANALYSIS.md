# CyberOS — تحليل الفجوات (Gap Analysis)

آخر تحديث: 2026-12-27، على `main` (`f3b28f3`) + branches مفتوحة مذكورة بالاسم.
السؤال اللي بيجاوب عليه الملف ده: التطبيق عنده إيه، محتاج إيه، وناقصه إيه —
بالمقارنة مع سيستم الـ bounty (estate)، والـ Space/الداشبورد، ومصادر
الأبحاث (sources)، والمكتبة (library). وكل فجوة ليها consumer وأولوية،
مش مجرد قائمة أمنيات.

**المستهلك الأساسي (consumer)**: صاحب التطبيق على موبايله — بيقرأ،
بيذاكر، وبيتابع شغل الـ bounty من غير ما يفتح لابتوب. أي ميزة ما
بتخدمش المستهلك ده في يومه الحقيقي أولويتها واطية مهما كانت شيك.

## اللي موجود فعلًا (Has) — من الكود

| القدرة | الحالة |
|---|---|
| حلقة يومية كاملة | Home / Daily Brief / Start Today / Review / Learn / Research / Notes / Bug Bounty / AI — شغالة offline |
| Research pipeline | ~20 مصدر seed، RSS/Atom + Markdown + link lists، categorize/dedupe، sync كل ~6h، staleness واضح |
| مكتبة curated في التطبيق | `blogs_links.json` + `resources.json` في assets، شاشات Blogs & Links وResources |
| مكتبة Notion كـ snapshot | `data/library/` في الريبو: 337 writeup بعد dedupe + 164 resource (2026-11-29) — JSON contract |
| Notes vault | wiki-links، tags، folders، graph، templates، study mode، بحث شامل |
| Bug bounty workspace | programs/assets/findings/checklists/report Markdown/next-action |
| AI اختياري آمن | vault مشفّر، https-only، أوضاع متعددة، hypothesis labeling، MiniRAG على النوتس |
| Radar/System snapshots | استيراد يدوي + sha256 pin + رفض TAMPERED |
| GitHub client مقيّد | owner repos، drafts/issues، token ما بيطلعش برّه api.github.com |
| Backup | تصدير/استيراد كل البيانات مع validation، من غير الأسرار |
| Design tokens | ألوان/خطوط/مسافات/قراءة + contrast gate بتيست (2026-12-27) |
| Daily Reading | ranked study queue + resume — على branch `9404c37`، لسه مش merged |

## الفجوات (Needs / Missing) — بالمقارنة

### ١) مقابل سيستم الـ bounty (estate: scope→radar→recon→hunt→prove→report→reward)

| الفجوة | الأثر على المستهلك | الأولوية |
|---|---|---|
| الـ snapshots يدوية: لازم ينزّل ملف ويختاره بنفسه عشان يشوف radar/system طازة | البيانات على الموبايل دايمًا قديمة بخطوة؛ الـ Space/الداشبورد أطزج منه | **P0** |
| مفيش view لحالة الخلايا (cells/verdicts/seats/counters) | ما يقدرش يعرف من الموبايل الشغل وصل فين | P1 |
| findings التطبيق منفصلة عن سجلات الـ estate | كتابة مزدوجة أو انحراف بين النسختين | P1 |
| مفيش تنبيه عند تغيّر radar (هدف جديد/تغيّر policy) | بيكتشف التغيّر متأخر | P1 |
| مفيش report draft بيروح للـ estate كـ branch/PR draft | النسخ واللصق اليدوي | P2 |

### ٢) مقابل الـ Space / الداشبورد

الـ Space بيعرض حالة حية من السيستم؛ التطبيق بيعرض حالة محلية + snapshot
قديم. الفجوة مش شكلية: مصدرين للحقيقة بيتنافسوا. الحل مش نسخ الداشبورد
في التطبيق، الحل إن التطبيق يقرأ نفس المصدر (git) ويعرض منه الجزء
اللي يهم على الموبايل: counters، آخر verdicts، أهداف radar الطازة،
والخطوة الجاية. أي عرض تاني تكرار.

### ٣) مقابل مصادر الأبحاث (sources)

| الفجوة | الأثر | الأولوية |
|---|---|---|
| مفيش إدارة مصادر من الواجهة (add/remove/toggle) — الـ seed ثابت والتعديل من الكود | ما يقدرش يضيف مصدر جديد من الموبايل | P1 |
| مفيش قياس جودة مصدر (كام عنصر اتفتح/اتحوّل لنوت/finding) | الترتيب والاختيار بالحس مش بالبيانات | P2 |
| مفيش full-text محلي للمقالات — العنوان والملخص بس | القراءة العميقة محتاجة متصفح وإنترنت | P2 |
| Daily Reading لسه branch | أهم شاشة قراءة مش في إيد المستهلك | **P0 (merge)** |

### ٤) مقابل المكتبة (library)

| الفجوة | الأثر | الأولوية |
|---|---|---|
| مكتبة Notion (360 writeup / 338 tip) وصلت التطبيق كروابط بس، مش كمحتوى قابل للفلترة بالـ vuln type والـ tip category جوه Research | المكتبة موجودة كقائمة، مش كأداة دراسة | P1 |
| حالة القراءة (read/note path) في Notion مش راجعة للتطبيق ولا العكس | تقدم الدراسة متشتت | P2 |
| مفيش توليد بطاقات/أسئلة من writeups المكتبة تلقائيًا | التحويل من قراءة لحفظ يدوي | P2 |
| الـ snapshot بتاريخ 2026-11-29 وبيقدم | روابط ميتة ومحتوى ناقص مع الوقت | P2 |

### ٥) فجوات منتج عامة

| الفجوة | الأولوية |
|---|---|
| مفيش self-update: التحديث = تنزيل APK يدوي من Releases | **P0** |
| Dark-only، مفيش light theme لقراءة النهار | P2 |
| خط عربي مخصوص (IBM Plex Sans Arabic مثلًا) بدل خط النظام | P2 |
| هجرة literals المسافات/الألوان للـ tokens (تدريجية، ~540 literal) | P3 |
| أيقونات Material core بس؛ شاشات كتير أيقونتها تقريبية | P3 |
| مفيش widget لليوم (cards due + next topic) على الشاشة الرئيسية | P3 |

## الحل المحوري: GitHub sync + Self-update

فجوتين P0 بيتحلوا بآلية واحدة: التطبيق بيقرأ من GitHub (الريبو الخاص
بتاعه وريبو الـ estate) بـ token من الـ vault، قراءة بس، مع تحقق hash.

### GitHub sync (بيانات)

1. **مصدر الحقيقة git**: ملفات snapshot في الريبو (`radar_snapshot.json`,
   `system_snapshot.json` + manifests) بتتولّد من السيستم وتتكومّت،
   والتطبيق بيجيبها من raw/API على فترات (WorkManager) أو يدويًا.
2. **نفس عقد الأمان الحالي**: sha256 pin من الـ manifest قبل العرض،
   TAMPERED = ما يتعرضش. الاستيراد اليدوي يفضل كـ fallback offline.
3. **Token مقيّد**: fine-grained، read-only، على الريبوهات دي بس،
   في الـ vault، وبيروح لـ GitHub بس (نفس قاعدة الـ client الحالي).
4. **Staleness صريح**: "آخر sync من ساعتين، snapshot من امبارح" —
   عمره ما يعرض قديم على إنه طازة.
5. **اتجاه واحد في الأول**: قراءة بس. الكتابة (finding → draft PR)
   مرحلة تانية بعد ما القراءة تثبت، وبنفس قاعدة drafts-only.

### Self-update (التطبيق نفسه)

1. فحص GitHub Releases (نفس الريبو) عن version أحدث من المثبّت.
2. تنزيل الـ APK + التحقق من SHA-256 المنشور مع الـ release قبل
   ما يعرض التثبيت — mismatch = رفض صريح.
3. التثبيت عبر Android package installer intent (المستخدم بيأكد
   بنفسه؛ مفيش تثبيت صامت ومفيش تجاوز لصلاحيات النظام).
4. إشعار هادي عند وجود تحديث، وقابل للإسكات؛ مفيش إجبار.
5. ملحوظة توقيع: الـ self-update بيشتغل بس لو الـ APK الجديد موقّع
   بنفس المفتاح — انظر `SIGNING-KEY.md` قبل أي release.

ده بيخلي التطبيق مميز فعلًا عن أي قارئ feeds: **موبايل بيقرأ حالة
سيستم الـ bounty الحية من git، وبيحدّث نفسه بنفس آلية التحقق**.

## ميزات مميزة تستاهل البناء (distinctive) — مرتبة بالمستهلك

| الميزة | ليه مميزة | تعتمد على |
|---|---|---|
| Radar change alerts: تنبيه لما هدف جديد أو policy تتغيّر في الـ snapshot | بيحوّل الموبايل لحساس رادار حقيقي | GitHub sync |
| Counters/verdicts على Home: آخر verdict وعدادات السيستم من الـ snapshot | حالة الشغل في نظرة، من غير داشبورد | GitHub sync |
| Daily Reading من المكتبة مرتّب بوزن (vuln type × حداثة × ما اتقراش) | قراءة موجّهة مش تصفح عشوائي | merge `9404c37` + library في Research |
| Hypothesis tracker: فرضيات الـ AI/findings بحالة وموعد تحقق، amber لحد ما تتأكد | بيمنع الفرضية تتحول لحقيقة بالتكرار | موجود جزئيًا (findings) |
| Finding → draft PR للـ estate من الموبايل | بيقفل الحلقة report→reward من غير لابتوب | GitHub sync مرحلة ٢ |
| بطاقات مراجعة تتولّد من writeup اتقرأ | قراءة بتتحول لحفظ تلقائيًا | CardGen موجود |

## ترتيب التنفيذ المقترح

1. **Merge Daily Reading** (`9404c37`) — قيمة جاهزة، صفر بناء جديد.
2. **GitHub sync قراءة** للـ radar/system snapshots (بيشيل أكبر فجوة P0).
3. **Self-update** بنفس قناة التحقق (SHA-256 + installer intent).
4. **Library في Research** بفلاتر vuln/tip category + إدارة sources من الواجهة.
5. **Counters/alerts** على Home من الـ snapshot المتزامن.
6. الباقي P2/P3 عند لمس الشاشات المعنية، مش كمشاريع منفصلة.

كل خطوة: تيست pure logic قبل الـ UI، وstaleness/فرضية متوسّمة بصريًا،
ومفيش كتابة على GitHub غير drafts وبموافقة صريحة.
