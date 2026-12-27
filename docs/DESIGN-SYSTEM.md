# CyberOS — نظام التصميم (Design System)

آخر تحديث: 2026-12-27. الكود: `ui/theme/Color.kt` + `Tokens.kt` + `Theme.kt`.
القاعدة: الشاشات بتستهلك tokens، ما بتخترعش أرقام. أي قيمة جديدة تدخل
هنا الأول وتتغطّى بتيست لو ليها قاعدة قابلة للقياس (`DesignTokensTest`).

## الهوية

Dark-only، أسطح near-black zinc، accent واحد emerald. التطبيق أداة قراءة
وشغل ليلي قبل ما يكون واجهة استعراض: تباين عالي، زخرفة قليلة،
وكل لون ليه معنى ثابت (مش ديكور).

## الألوان (Color tokens)

| Token | Hex | الدور |
|---|---|---|
| `CyberBackground` | `#09090B` | خلفية الشاشة |
| `CyberSurface` | `#101013` | كروت وقوائم |
| `CyberSurfaceRaised` | `#18181B` | سطح فوق سطح (chips، dialogs) |
| `CyberBorder` | `#27272A` | حدود فاصلة (زخرفية — انظر ملحوظة التباين) |
| `CyberText` | `#FAFAFA` | نص أساسي |
| `CyberTextMuted` | `#A1A1AA` | نص ثانوي/meta |
| `CyberAccent` | `#10B981` | primary: أفعال، اختيار، مؤكد/إيجابي |
| `CyberAccentText` | `#34D399` | نص accent على داكن |
| `CyberAccentContainer` | `#0A3A2A` | خلفية accent هادية |
| `CyberDanger` / `DangerText` / `DangerContainer` | `#F87171` / `#FCA5A5` / `#2A1215` | حذف، خطأ، "ما تثقش في ده" |
| `CyberWarning` / `WarningText` / `WarningContainer` | `#FBBF24` / `#FCD34D` / `#2E2207` | بيانات قديمة (stale)، فرضية/غير مؤكد، محتاج انتباه |
| `CyberInfo` / `InfoText` / `InfoContainer` | `#60A5FA` / `#93C5FD` / `#12233D` | روابط، تمييز محايد، tertiary |
| `CyberGraphEdge` | `#2E3B4E` | خطوط الـ graph |

معاني ثابتة عبر التطبيق كله: **emerald = مؤكد/تمام، amber = فرضية أو
قديم، red = خطر/مرفوض، blue = معلومة محايدة**. خصوصًا في مخرجات الـ AI
والـ findings: الفرضية amber دايمًا، عمرها ما تبقى emerald قبل التحقق البشري.

### التباين (Contrast) — مُقاس مش بالعين

WCAG 2.2 AA: نص عادي ≥ 4.5:1، نص كبير ومكونات UI ≥ 3:1، والنسب ما
بتتقرّبش لفوق. كل أزواج النص/الخلفية في الجدول ده محسوبة بـ
`CyberContrast` ومتحارسة في `DesignTokensTest.everyTextPairPassesAaNormal`:

| الزوج | النسبة |
|---|---|
| Text / Background | 19.06 |
| TextMuted / Background | 7.76 |
| TextMuted / SurfaceRaised (الأقل) | 6.91 |
| AccentText / AccentContainer | 6.61 |
| AccentOn / Accent (نص الزرار) | 7.40 |
| DangerText / DangerContainer | 9.25 |
| WarningText / WarningContainer | 10.80 |
| InfoText / InfoContainer | 8.73 |

ملحوظة صادقة: `CyberBorder` على الخلفية 1.34:1 — ده مقصود كفاصل زخرفي،
بس معناه إن الحد لوحده ما ينفعش يكون الدليل الوحيد على عنصر تفاعلي
(WCAG 1.4.11 بيطلب 3:1 للمكونات ذات المعنى): الأزرار والحقول لازم
تتميّز بالنص/الأيقونة/الخلفية كمان، مش بالبوردر بس.

## الخطوط (Typography)

أحجام Material 3، بس leading (line height) أوسع لراحة القراءة،
و`letterSpacing = 0` في كل حتة — الـ tracking بيكسّر اتصال حروف العربي،
فعشان كده شيلنا tracking الـ labels الافتراضي بتاع Material.

| Style | الحجم | Line height | النسبة | الاستخدام |
|---|---|---|---|---|
| displayLarge | 57sp | 64sp | 1.12 | أرقام/عناوين ضخمة نادرة |
| headlineMedium | 28sp SemiBold | 36sp | 1.29 | عناوين شاشات |
| headlineSmall | 24sp SemiBold | 32sp | 1.33 | عناوين أقسام كبيرة |
| titleLarge | 22sp SemiBold | 30sp | 1.36 | عنوان شاشة/كارت رئيسي |
| titleMedium | 16sp SemiBold | 24sp | 1.50 | عناوين كروت وقوائم |
| titleSmall | 14sp SemiBold | 21sp | 1.50 | عناوين صغيرة |
| bodyLarge | 16sp | 26sp | **1.625** | قراءة طويلة (research, notes, topics) |
| bodyMedium | 14sp | 23sp | **1.64** | قوائم وملخصات |
| bodySmall | 12sp | 18sp | 1.50 | meta/caption — أصغر نص محتوى مسموح |
| labelLarge/Medium/Small | 14/12/11sp Medium | 20/17/16sp | ~1.45 | أزرار، chips، tabs |

### راحة القراءة (Reading comfort)

- العربي محتاج leading أكبر من اللاتيني: الصواعد والنوازل والتشكيل
  بيخبطوا في بعض عند leading ضيّق. عشان كده body عند ~1.6x بدل
  افتراضي Material (~1.43x). التيست بيحرس النطاق 1.5–1.8.
- طول السطر المستهدف 45–75 حرف (`CyberReading.maxLineChars = 68`):
  على الموبايل ده بيتحقق بالـ gutter مش بعرض ثابت.
- فاصل الفقرات = نص سطر body (`paragraphGap = 13dp`) عشان الإيقاع
  يفضل ثابت وانت بتسكرول.
- مفيش نص محتوى أصغر من 12sp. الـ 10sp اللي كانت موجودة في حتة واحدة
  في الكود دي مخالفة معروفة، تتصلّح عند لمس الشاشة دي.
- الخط الافتراضي للنظام (Roboto/Noto Sans Arabic على أغلب الأجهزة).
  خط عربي مخصوص (زي IBM Plex Sans Arabic) تحسين مستقبلي — انظر الـ gaps.

## المسافات والأشكال (Spacing & shape)

شبكة 4dp (`CyberSpacing`): `xxs 2 · xs 4 · sm 8 · md 12 · lg 16 · xl 24 · xxl 32`.
Gutter الشاشة = `lg (16dp)`. أقل touch target = 48dp.
Radii (`CyberRadius`): `sm 8 · md 12 · card 16 · lg 24`، ومتوصلة
بـ Material `Shapes` في `Theme.kt`.

الواقع الحالي (مقاس 2026-12-27): الكود فيه ~540 literal من نوع `N.dp`،
أغلبها على الشبكة أصلًا (8dp ×190، 16dp ×91، 12dp ×63، 4dp ×37)،
وفيه انحرافات (6dp ×66، 10dp ×35، 14dp ×16). الهجرة للـ tokens تدريجية:
أي شاشة بتتلمس لأي سبب تتحوّل للـ tokens في نفس التعديل، من غير
big-bang refactor. نفس الكلام للألوان: مفيش hex برّه `Color.kt`
إلا `KnowledgeGraphScreen` (اتغطّى بـ `CyberGraphEdge` كتوكن،
والشاشة تستهلكه عند أول لمسة — ما لمسناهاش هنا عشان merge-clean).

## عربي / RTL

- `supportsRtl=true`، والنصوص ثنائية اللغة عبر `Lang.t(en, ar)`.
- استخدم `start/end` مش `left/right` في الـ padding والمحاذاة.
- المصطلحات التقنية بتفضل إنجليزية جوه الجملة العربي (IDOR, writeup,
  finding) — ده أسلوب المستخدم نفسه، مش نقص ترجمة.
- الأرقام والـ hashes والـ URLs دايمًا LTR حتى في سياق عربي.

## قواعد الشاشات

1. عنوان واحد واضح + فعل أساسي واحد ظاهر؛ الباقي secondary.
2. كل حالة ليها شكل: loading / empty (`EmptyState`) / error / stale (amber).
   البيانات القديمة تتوسّم stale، ما تتقدّمش كأنها طازة.
3. الفرضية ≠ المؤكد بصريًا (amber مقابل emerald) في AI وfindings وradar.
4. الكروت: `surface` + radius `card` + padding `lg`؛ الفصل بالمسافة
   قبل البوردر.
5. الأيقونات Material core بس حاليًا — أي أيقونة ناقصة تتسجّل gap
   مش تترسم emoji.

## Merge-clean مع Daily Reading

تعديلات التصميم دي محصورة في `ui/theme/` + تيست + docs، وما لمستش أي
ملف في branch الـ Daily Reading (`9404c37`: ResearchScreen/Detail,
DailyBrief, Home, CyberOSApp, ResearchState). الشاشات دي هتاخد الـ
typography والـ shapes الجديدة تلقائيًا من الـ theme بعد الـ merge،
من غير أي تعديل فيها — وده مقصود: راحة القراءة توصل لقارئ الـ Daily
Reading من غير ما نخلق conflict.
