# خطة تنفيذ Main والتصميم العام — Main Implementation Plan

> **الحالة:** خطة معتمدة للتنفيذ على مجموعات، كل مجموعة = commit واحد.
> بعد كل commit يتحدّث جدول التقدّم في آخر الملف (الحالة + hash + ما أُنجز).
> **المصادر بالترتيب اللي طلبه صاحب التطبيق (2027-01-01):**
> 1. `main.md` — brief المعمارية والهيكل العام (اتجاه ملزم).
> 2. `ideas.md` — أفكار مختارة بأرقام MT/YOUR/G/H/L (كلها من رسالة صاحب التطبيق).
> 3. `blife_main___desing.pdf` — نسخة ملوّنة من
>    [MAIN-AND-DESIGN-IDEAS.md](MAIN-AND-DESIGN-IDEAS.md): الصفوف المظللة
>    **أخضر أو أزرق** تُنفَّذ، وصفوف **[من المستخدم]** تُنفَّذ.
>    الصفوف غير الملوّنة وغير الموسومة **خارج النطاق** إلا ما كان اعتماداً
>    تقنياً لا غنى عنه لبند مختار (مُعلَّم «اعتماد» في مكانه).
>
> **قواعد ثابتة لا تتغير:** offline-first وبدون INTERNET؛ إخفاء الواجهة لا
> يعطّل الميزة ولا يمسح بيانات؛ Notes ≠ Ideas؛ أربع مستويات إعدادات
> (عام/قسم/صفحة-عنصر/ميزة) وثلاثة نطاقات للصفحات؛ Filter ≠ Search؛
> لا كود formatting في المحرر؛ ألوان بقواعد المستخدم؛ لا Rust إلا ببوابة
> القياس في main.md §10.3؛ وحدة واحدة (single module)؛ لا إعادة كتابة
> لمنطق شغال.

## 1. جرد المختار — Selected Inventory

### 1.1 أخضر في الـPDF (3)
Undo Layout · Day/Night Room Light · Multi-Room.
> معنى الأخضر مقابل الأزرق غير مكتوب في أي مصدر — سؤال Q-A تحت.
> الخطة تعاملهما معاً «يُنفَّذ»، والأخضر أولوية مبكرة داخل مجموعته.

### 1.2 أزرق في الـPDF (52)
- **Main مشترك:** Live State on Slot، Badge Rules، Edit Mode UX،
  Per-Type Settings Levels، First-Run Builder، Empty Slot with Soul،
  Performance Budget، Accessibility Twin.
- **Room:** Wall vs Floor Zones، Camera Presets، Living Details،
  Pet in the Room، Focus Desk Mode، 2D Top-Down Editor، Seasonal Decor،
  Room Performance Fallback.
- **Orbit:** Moons for Inner Items، Calm Motion Rules، Center Choice،
  Zoom Levels، Timeline Orbit Live، Orbit Fallback List.
- **Dashboard:** Scrollable by Design، Sticky Context Header،
  Widget Catalog، Groups & Collapse، Quick Actions Row، Scroll Memory،
  Pull to Refresh Local، Dashboard Pages.
- **تصميم عام:** Section Registry Shell، Predictive Back Harmony،
  Typography Scale، Dark/Light Parity، Error with Recovery،
  Settings Design Consistency (جزئي)، RTL First-Class،
  Onboarding by Building Main، Design Preview Sandbox،
  Home Widgets from Slots، Share Target، App Shortcuts،
  Lock-Screen Glance، Tablet & Foldable Layouts.
- **Clock:** Clock as Section، Next Alarm Everywhere، Alarm with Purpose،
  Gentle Wake.
- **ربط:** Open in Place، Return to Main State، Search Highlights Slot،
  Vault Privacy on Main، Layout Export/Import، Design Changelog.

### 1.3 [من المستخدم] في MAIN-AND-DESIGN-IDEAS (14 صفاً)
One Slot Model، Slot Content Types، Presets by Context، Furniture Catalog،
Openable Containers، Room Shells، Surface & Material Rules،
Moons for Inner Items (أزرق أيضاً)، Scrollable by Design (أزرق أيضاً)،
Navigation You Choose، Back that Respects Place، Color Roles User Rules،
Settings Design Consistency (أزرق جزئياً)، Clock as Section (أزرق أيضاً).
وفي [IDEAS-REGISTRY.md](IDEAS-REGISTRY.md): Adaptive Shell،
Main Tab Customization.

### 1.4 ideas.md — كلها مختارة (38)
- **Room (29):** MT1 غرفة لكل وضع، MT2 حاجات تفتح وتقفل، MT3 اسم على
  الحاجة، MT4 حاجات جوه حاجات، MT6 أي عنصر مش تبويبات بس، MT7 وضع حر،
  MT8 لون لكل حاجة، MT9 كاميرا بشروطك، MT10 نور الغرفة مع الوقت،
  MT11 حاجات على الحيطة، MT12 الدرج يعرف اللي جواه، MT13 ضغطة طويلة،
  MT14 المثبّت قدام، MT15 بحث الغرفة، MT16 ترتيب الغرفة (tidy)،
  MT17 حاجة تفتح لوحدها، MT18 الغرفة تحكي يومك، MT19 وضع الشكل بس،
  MT20 مقياس الغرفة، MT21 تصدير/استيراد الغرفة، MT22 نسخ غرفة،
  MT23 فتح اللي جوه بضغطة، MT25 تاريخ الغرفة، MT27 غرفة خفيفة،
  MT29 لما السطح يمتلئ، MT30 ودجت الغرفة، MT31 سحب الحاجة لفتحها،
  MT33 تنزل في مكانها، YOUR-2 حيوانات في الغرفة.
- **Orbit (2):** MT38 دوران تلقائي، MT39 تدوير باليد.
- **Dashboard (1):** MT46 اللوحة تحفظ مكانك + أكتر من لوحة.
- **Main كله (3):** MT5 إضافة/حذف تبويب، MT50 تذكّر آخر وضع،
  YOUR-1 أكتر من صفحة Main بقواعد وقت وBackup وأسماء وعدد غير محدود.
- **خارج Main (3):** G10 بروفايلات إعدادات، H10 وقت داخل التطبيق،
  L11 الغرفة تتبع شكل التطبيق.

### 1.5 main.md — التزامات هيكلية
هيكل ثلاث طبقات (App/Feature Shell/Content)؛ كائنات مستقلة والوضع ≠ ملكية؛
محركات قابلة لإعادة الاستخدام؛ شريط علوي ببحث/أوامر عالمي؛ **Main في
المنتصف أكبر ومرفوعة** وحولها 4 خانات يختارها المستخدم (Main+4 أو
Main+3+More Actions)؛ More Actions اختياري؛ تنقل جانبي اختياري؛
Main بثلاثة أوضاع على نموذج Workspace واحد ومجموعات وWork/Customize؛
Orbit عناقيد؛ Room 3D بكاميرا مرتفعة مائلة (اتجاه Youtubers Life) وأثاث
وحاويات وإضاءة وكاميرا وأداء/بديل؛ Dashboard تمرير عمودي حقيقي؛
Presets/Workspaces متعددة؛ بحث عالمي + `/` أوامر من سجل إجراءات؛
كل قسم بعرضه الخاص وعقد قدرات؛ إعدادات تُصمَّم مع كل ميزة (جرد + schema
+ نطاق/أسبقية + مصطلحات List/Floated/Pop-up/Full/Slider/Text)؛
أساسيات UI وتفاعل ومعاينة موحدة؛ تنظيم كود بالمسؤوليات من غير نقل أعمى؛
Kotlin افتراضياً وRust ببوابة؛ سلامة بيانات وترحيل؛ Definition of Done.

### 1.6 خارج النطاق صراحة (غير ملوّن وغير موسوم)
من الـPDF: Main Search & Capture Bar (لكن بحث main.md §5 العالمي داخل —
الفرق: شريط Main الإضافي خارج)، Room Labels (موجود في النموذج، يأتي
ضمنياً مع Room)، Photo Wall، Orbit Meaning، Constellation Links،
Gravity by Urgency، Ring Groups، Orbit Labels & Trails، Eclipse Focus،
Interactive Widgets، Widget Stacks، Fluid Grid (شبكة اللوحة الأساسية
اعتماد تقني)، KPI Strip Rules، Charts that Explain، Today Timeline
Widget، Density Modes، Print/Share Snapshot، Deep Link Everywhere
(روابط داخلية أساسية اعتماد تقني للفتح/البحث)، Design Tokens (اعتماد
تقني للثيم)، Shape & Spacing، Motion with Meaning (أساسيات حركة
اعتماد)، Icon Language، State Language، Skeleton، Exact Alarm Honesty
(**لكن** إذن المنبه الدقيق لازم تقنياً لـClock — يُطلب بصدق، Q-C)،
Timers from Anywhere (مؤقتات داخل Clock نفسها داخلة)، World & Hijri
Clock، Alarm Backup & Restore (**لكن** منبهات في Backup اعتماد سلامة
بيانات — تدخل)، Badges from Notifications، Automation Triggers on Main
(قواعد وقت YOUR-1 داخلة، محفزات أوسع خارج)، Drag Between Sections،
Main Reflects Relations (حالة حية مختصرة داخلة)، Capture Routing،
Daily Close، Item Picker with Preview (**اعتماد لا غنى عنه** لـMT6/
Slot Types — يدخل بأبسط صورة بحث+معاينة).
أي بند خارج يرجع فقط بقرار جديد من صاحب التطبيق.

## 2. المجموعات — كل مجموعة commit واحد

ترتيب اعتماد: أساس ← هيكل ← نموذج Main ← أوضاع ← Clock ← أسطح خارجية ←
إغلاق. كل مجموعة: بناء محلي + اختبارات + تحديث هذا الملف + تقرير؛
الـpush بكلمة صاحب التطبيق كالعادة. إصدار debug يزيد مع كل مجموعة كود.

### G0 — جرد وخط أساس (docs)
- خريطة الكود الحالي مقابل مسؤوليات main.md §9 (من غير نقل ملفات)،
  جرد إعدادات كل قسم، قائمة ما لن يتغير، جدول قرار Kotlin/Rust
  (الافتراضي: Kotlin كله؛ Rust مرشح فقط لاحقاً لهندسة Room/بحث إن قيس).
- أين: `docs/architecture/` + هذا الملف. تحقق: مراجعة صاحب التطبيق للخطة.

### G1 — سجل الأقسام + عقد القدرات (Section Registry)
- سجل واحد يعرّف كل قسم: id، اسم/أيقونة، route، فتح عنصر، أنواع كائنات
  للبحث/Main، إجراءات مسجلة، schema إعدادات، قدرات اختيارية.
  التبويبات/الجانبي/Main تتولد منه (Section Registry Shell أزرق،
  Adaptive Shell، main.md §6.1). سلوك ظاهر كما هو تماماً.
- أين: `core/` جديد خفيف + تسجيل من كل `ui/<section>`؛ لا لمس منطق.
- بيانات/Backup: لا شيء. تحقق: اختبارات سجل + لا تغيير سلوك.

### G2 — هيكل التطبيق والتنقل (App Shell)
- شريط علوي يحترم insets + مدخل بحث/أوامر عالمي (الواجهة هنا، المحرك G3).
- شريط سفلي: **Main منتصف أكبر ومرفوعة** + 4 خانات يختارها المستخدم؛
  Main+4 أو Main+3+More Actions؛ More Actions اختياري بمحتوى مختار
  وبحث/ترتيب/إخفاء؛ تنقل جانبي اختياري (drawer هاتف، rail واسع —
  Tablet & Foldable أزرق)؛ إخفاء ≠ حذف/تعطيل، المخفي يصل بالبحث؛
  افتراضيات أول تشغيل + استعادة افتراضي؛ منع تكرار غير مقصود.
- Back خطوة خطوة يحترم المكان + Stay/Exit (من المستخدم) وPredictive
  Back Harmony (أزرق)؛ حالة تنقل محفوظة؛ MT50 آخر وضع Main؛ MT5
  إضافة/حذف تبويب من إعدادات التنقل.
- إعدادات: Navigation & Main (عام): الخانات، More، الجانبي، تبويب
  بداية، أسماء/أيقونات (Navigation You Choose/Q1 — بهذا يُحسم Q1
  بمواصفة main.md). Backup: تفضيلات التنقل.
- أين: `ui/home/HomeScreen.kt` يعاد تنظيمه هيكلاً فقط + مكوّنات shell.

### G3 — بحث عالمي وسجل إجراءات (Search & Commands)
- بحث نصي عبر الأقسام والكائنات (ملاحظات/أفكار/شيتات/أشخاص/Roadmaps/
  مهام/مجموعات) مجمّع/مفلتر بالنوع، يفتح الأصل؛ `/` أوامر من سجل
  إجراءات (id، أسماء/بدائل عربي-إنجليزي، وصف، فئة، كلمات، شروط إتاحة،
  معاملات، منفذ، تأكيد للمدمر) تنادي نفس use cases الواجهة.
  `/note /idea /task /sheet /person /roadmap /open /remind` بداية.
- Search Highlights Slot (أزرق) يأتي بعد G5 (ينوّر خانة Main) — هنا
  واجهة الربط فقط. أين: `ui/search/` + سجل في `core/`.
- تحقق: اختبارات سجل/فلترة/معاملات؛ لا تنفيذ بالكتابة صدفة.

### G4 — محرك إعدادات موحد + جرد كامل
- Schema إعلاني (مفتاح، تسمية/وصف، نوع، افتراضي، قيم/مدى، تحقق،
  شرط ظهور/تفعيل، نطاق، فئة، تحكم، ترحيل) يولّد: عرض موحد، حفظ،
  Backup، بحث/فلتر إعدادات، جلسة Done/Cancel — يقتل قوائم «~7 أماكن»
  اليدوية. أسبقية: افتراضي عام ← قسم ← مجموعة ← عنصر/صفحة،
  تغيير الافتراضي لا يدهس overrides، reset للموروث.
- مصطلحات main.md §7.4 حرفياً؛ اتساق تصميم الإعدادات (أزرق/من المستخدم)؛
  G10 بروفايلات إعدادات (دراسة/إجازة بضغطة، لا تمس overrides الصفحات).
- ترحيل آمن من prefs الحالي (118 مفتاحاً) من غير فقد؛ Backup/استعادة
  بأنواع وفية (درس Float). أين: `data/prefs/` + `ui/settings/`.
- **مخاطرة عالية:** أكبر مجموعة؛ تُبنى خلف نفس الواجهات الحالية.

### G5 — نموذج Main Workspace (البيانات)
- Workspace/Placement/Group ككائنات مستقلة بـUUID: خانة = قسم كامل/
  عنصر داخلي/مجموعة/عرض محفوظ/إجراء/ساعة/فاضي مقصود (One Slot +
  Slot Types من المستخدم)؛ نفس الكائن في أماكن متعددة بمرجع لا نسخة؛
  حذف من Main ≠ حذف الأصل؛ كائن مصدر مفقود يتعامل برشاقة.
- YOUR-1: صفحات Main متعددة بأسماء وعدد غير محدود، تبديل سريع من
  Actions أو الشريط العلوي، قواعد وقت مرنة (يومي/أسبوعي/مخصص)، Backup
  كامل؛ Presets by Context (من المستخدم) = نفس الآلية باسم وسياق.
- Undo Layout (أخضر) + MT25 تاريخ ترتيب (نسخ، رجوع بضغطة، فرق قبل
  الرجوع؛ افتراضي مقترح 10، بعد الإفلات) + Design Changelog (أزرق) +
  Layout Export/Import (أزرق) + MT21 تصدير/استيراد غرفة + MT22 نسخ غرفة.
- Schema Room جديد (جداول workspace/placement/group/history) بترحيل
  إضافي + Backup/استيراد + اختبارات ترحيل وround-trip.
- منتقي عناصر ببحث عربي/إنجليزي + معاينة (اعتماد MT6) على محرك
  mentions/search القائم.

### G6 — Main مشترك: تحرير وحالة وإعدادات
- Work/Customize منفصلان؛ Edit Mode UX (أزرق): ضغطة طويلة/زر، شريط
  أدوات، Done/Cancel بجلسة؛ MT13 أدوات من الحاجة نفسها؛ Empty Slot
  with Soul (أزرق)؛ Live State + Badge Rules (أزرق) + MT18 الغرفة تحكي
  يومك؛ MT19 وضع الشكل بس (إخفاء أسماء/أرقام)؛ Vault Privacy (أزرق).
- Per-Type Settings Levels (أزرق): عام/نوع/خانة بلغة المستويات الأربعة.
- First-Run Builder + Onboarding by Building Main (أزرق): اختيار نوع
  بمعاينة + 5 خانات مقترحة؛ Design Preview Sandbox (أزرق).
- Performance Budget + Accessibility Twin (أزرق): عرض قائمة مكافئ
  TalkBack/خط كبير/تقليل حركة لكل نوع.
- Open in Place + Return to Main State (أزرق): معاينة في المكان، فتح
  كامل اختياري، رجوع بنفس كاميرا/تمرير/تحديد.

### G7 — Dashboard
- تمرير عمودي حقيقي (من المستخدم/أزرق) + Sticky Context Header +
  Scroll Memory + MT46 (مكان/تكبير محفوظ + لوحات متعددة) + Dashboard
  Pages (أزرق)؛ Widget Catalog (أزرق) بأنواع لكل قسم وأحجام؛
  Groups & Collapse؛ Quick Actions Row؛ Pull to Refresh Local.
- إعدادات لكل ودجت/لوحة؛ lazy rendering؛ لا بطاقة موحدة مفروضة.
- أين: `ui/home/` أو `ui/main/dashboard/` جديد. تحقق: تمرير/حفظ موضع.

### G8 — Orbit
- عناقيد مجموعات عائمة، وضع/حجم/مسافات مضبوطة، أسماء مقروءة، منع
  تداخل/ضياع خارج الشاشة، zoom/reset، حفظ ترتيب، شاشات صغيرة وكثرة.
- Moons (من المستخدم/أزرق)، Calm Motion Rules (أزرق)، MT38 دوران
  تلقائي بطيء **مطفأ افتراضياً** يقف باللمس، MT39 تدوير باليد بزخم
  ويرجع للترتيب، Center Choice، Zoom Levels، Timeline Orbit Live،
  Orbit Fallback List (أزرق كلها).
- إعدادات Orbit: حركة/سرعة/مركز/أسماء. لا فيزياء زخرفية مؤذية.

### G9 — Room: المشهد والهيكل
- محرك مشهد 3D معزول عن بيانات Main والتنقل: كاميرا مرتفعة مائلة،
  أرضية سطح ترتيب، حوائط خلفية/جانبية، سقف مخفي/باهت، عمق وظل تماس
  وحجب حقيقي (اتجاه main.md §4.5؛ تقنية Compose Canvas/CSS-3D-مكافئ
  تُحسم في G0 بلا مكتبة ثقيلة؛ Rust للهندسة فقط إن قيس).
- Room Shells (من المستخدم): استوديو/L/لوفت/مكتبة/حديقة/كوخ/معرض،
  أبعاد/سقف/شبابيك، أثاث ينتقل بترتيب نسبي؛ Surface & Material Rules
  (من المستخدم) + L11 الغرفة تتبع شكل التطبيق (اختياري، لا يدهس يدوي).
- Wall vs Floor Zones (أزرق) + MT11 حاجات على الحيطة + MT33 تنزل في
  مكانها (snap منطقي، تجاوز بدبل-ضغطة) + MT7 وضع حر/شبكة + MT20 مقياس.
- Camera Presets (أزرق) + MT9 مدى حركة كاميرا/إيقاف/رجوع.
- Day/Night Room Light (أخضر) + MT10 نور مع وقت الهاتف + لمبة يدوية.
- Room Performance Fallback (أزرق) + MT27 غرفة خفيفة (ظل/نبض/إطارات،
  تلقائي عند التقطيع)؛ التطبيق كله لا يعتمد على محرك 3D.

### G10 — Room: الأثاث والتفاعل
- Furniture Catalog (من المستخدم): مكتب/رف/دولاب/درج/لوحة/كنبة/سرير/
  نبتة/خزنة/ساعة حيطة/سجادة/نافذة، أي قطعة تقبل أي محتوى، أحجام/
  ارتفاعات/خامات/ألوان (MT8 لون لكل حاجة + باليتات جاهزة).
- Openable Containers (من المستخدم) + MT2 تفتح وتقفل بضغطة وتبقى
  مفتوحة عند الرجوع + MT4 حاجات جوه حاجات بعدّاد/أيقونات + MT12 الدرج
  يعرف اللي جواه (لون/أيقونة) + MT23 فتح اللي جوه بضغطة من اللمعة +
  MT3 اسم على الحاجة + MT14 مثبّت قدام + MT29 اقتراح تجميع عند الامتلاء
  (حد مقترح 12) + MT15 بحث الغرفة وتقريب + MT16 tidy بنسخة قبلها
  (مقترح 3) + MT17 حاجة تفتح لوحدها عند فتح التطبيق.
- MT31 سحب الحاجة للشريط السفلي يفتح قسمها/هي — **وضع عمل فقط، لا
  يغيّر الترتيب** (نص صاحب التطبيق حرفياً).
- Living Details (أزرق) قابلة للإيقاف، Focus Desk Mode (أزرق)،
  Seasonal Decor (أزرق) بجدولك، 2D Top-Down Editor (أزرق).
- Multi-Room (أخضر) + MT1 غرفة لكل وضع (عدد مقترح 2 كبداية افتراضية،
  لا سقف صلب — YOUR-1 عدد غير محدود يحكم) وتبديل من نفس المكان.
- Pet in the Room (أزرق) + YOUR-2: حيوانات تعيش في الغرفة تتحرك وتلعب
  وتكلمك من جوه وتمشي عند الضغط؛ إعدادات: وجودها، مين مسموح/ممنوع،
  ثابتة ولا حرة. (قسم pets موجود `ui/pets/` — إعادة استخدام لا بناء.)

### G11 — Clock رسمياً (قسم جديد)
- قسم Clock كامل في سجل الأقسام: منبهات، مؤقتات، ساعة إيقاف، تركيز
  (Pomodoro القائم يرتبط لا يتكرر)؛ خانة في الأنواع الثلاثة: ساعة
  حيطة/كوكب ساعة/ودجت؛ Next Alarm Everywhere (أزرق).
- Alarm with Purpose (أزرق): ربط بمهمة/عادة/Roadmap، سبب مكتوب، فتح
  الهدف بعد الإيقاف؛ Gentle Wake (أزرق): تدرج صوت/اهتزاز/إضاءة، غفوة
  بقواعد وحد أقصى، بلا ميكروفون/تتبع نوم.
- جدولة محلية موثوقة: إذن منبه دقيق يُطلب بشرح وبديل تقريبي (Q-C)،
  إعادة جدولة بعد إعادة تشغيل الجهاز، إشعارات بلا شبكة؛ منبهات في
  Backup/استعادة ومراجعة بعدها (اعتماد سلامة).
- إعدادات Clock كاملة (أصوات، غفوة، اهتزاز، هدف افتراضي…) بمستوياتها.
- أين: `ui/clock/` جديد + `notifications/` + جداول alarms/timers.

### G12 — تصميم عام: لغة وحالات
- Typography Scale (أزرق) عربي/إنجليزي وأرقام جدولية وتكبير نظام؛
  Color Roles User Rules (من المستخدم) على Smart Colors وفحص تباين؛
  Dark/Light Parity (أزرق) + أسود OLED اختياري؛ RTL First-Class
  (أزرق) مراجعة كل شاشة عربي أولاً؛ Error with Recovery (أزرق):
  ما ضاع/ما حُفظ/إصلاح-تراجع-تصدير، خصوصاً قبل مسح/استيراد.
- H10 وقت داخل التطبيق يُسجَّل وحده ويظهر في الملخص (إعداد إيقاف).
- هياكل كل قسم بعرضه الخاص (main.md §6): مراجعة outer shells فقط،
  لا إعادة كتابة محتوى.

### G13 — أسطح خارج التطبيق
- Home Widgets from Slots (أزرق/Q11) + MT30 ودجت الغرفة (الغرفة كلها/
  اللامعة بس، مقترح 2×2)؛ Share Target (أزرق) لصندوق التقاط؛
  App Shortcuts (أزرق) يختارها المستخدم؛ Lock-Screen Glance (أزرق)
  منبه/One Thing بلا محتوى حساس.
- كل سطح: إذن/سلوك نظام موثّق، إيقاف كامل، لا شبكة. **موافقة اللون
  الأزرق تُعد اعتماداً لهذه الأسطح** (كانت ❓) — تأكيد Q-D.

### G14 — تحقق وإغلاق
- Definition of Done main.md §13 بنداً بنداً؛ اختبارات تنقل/بحث/أوامر/
  إعدادات/حفظ ترتيب/استجابة/Offline؛ ترحيلات وBackup round-trip لكل
  جدول/إعداد جديد؛ أداء Main وRoom على جهاز ضعيف؛ PHONE-TEST جديد لكل
  مجموعة؛ تحديث سجلات الأفكار بحالة ما نُفذ (لا إعادة بناء).

## 3. إعدادات كل شيء — Settings Inventory (ملخص ملزم)
لكل مجموعة أعلاه جرد إعدادات قبل كودها (main.md §7.1): ما يُخصَّص،
سلوك، عرض، مظهر، تفاعل، افتراضيات، نطاق، اعتماديات، reset، حفظ،
معاينة حية، وما لا ينطبق ولماذا. افتراضيات مقترحة من ideas.md
(«proposal») تُعتمد كافتراضي قابل للتغيير ما لم يعترض صاحب التطبيق:
غرف 2 بداية، فتح لطيف ويبقى مفتوحاً، اسم دائماً متوسط، أيقونات محتوى،
وضع حر ويسأل عند إفلات خاطئ، كاميرا متوسطة وترجع، نور هاتف متوسط،
حيطة 4، درج لون ويرجع فاضياً، أدوات 5 فوق الحاجة، مثبّت فوق الكل
شفاف، بحث فوق ويقرّب، tidy نسخة و3 محفوظة، لا فتح تلقائي افتراضياً،
شارات نقطة وتختفي عند الإتمام، إخفاء أسماء+أرقام ويرجع بضغطة، مقياس
متوسط والكل ظاهر، تصدير ترتيب+ألوان ويسأل قبل استبدال، نسخ لجدول/
ألوان لغرفة جديدة، قائمة صغيرة واللمعة بس قابلة للضغط، تاريخ 10 بعد
الإفلات، خفيفة ظل+نبض وتلقائي، حد امتلاء 12 واقتراح مجموعة، ودجت
لامعة 2×2، سحب يفتح الحاجة بلا تأكيد، snap وبدبل-ضغطة تجاوز، Orbit
بطيء **مطفأ** وزخم ويرجع، لوحات 3 وآخر مكان، تبويبات حد 12، آخر وضع،
بروفايلات 2 وتبديل من الشريط، تسجيل وقت يعمل ويظهر، غرفة تتبع الشكل
ولا تدهس يدوياً.

## 4. تعارضات وأسئلة اعتماد
- **Q-A:** معنى الأخضر مقابل الأزرق؟ الخطة: كلاهما تنفيذ، الأخضر مبكر.
- **Q-B:** MT1 «غرف 2 (proposal)» مقابل YOUR-1 «عدد كبير/غير محدود»:
  الخطة غير محدود، 2 افتراضي بداية فقط.
- **Q-C:** إذن Exact Alarm + إعادة جدولة بعد reboot + إشعارات Clock:
  لازم تقنياً؛ يُطلب داخل التطبيق بشرح، لا صلاحية صامتة.
- **Q-D:** أسطح G13 كانت ❓ Q11 وصارت زرقاء: تُعد معتمدة؟
- **Q-E:** Main منتصف مرفوعة (main.md) تغيّر شكل التنقل الحالي جذرياً
  وتحسم Q1؛ تبويب البداية = Main افتراضياً؟
- **Q-F:** تقنية Room 3D في Compose (Canvas مخصص مقابل مكتبة):
  تُحسم G0 بقياس، بلا اعتماد ثقيل وبلا Rust إلا ببوابة.
- **Q-G:** Presets بجدول وقت (❓ سابقاً، من المستخدم + YOUR-1):
  الخطة تنفذ قواعد وقت YOUR-1؛ تبديل تلقائي صامت أم بإشعار/تأكيد؟
- **Q-H:** G10 بروفايلات إعدادات مقابل Presets Main: نظامان منفصلان
  (إعدادات عامة / ترتيب Main) لا يندمجان — تأكيد الفصل.

## 5. مخاطر
G4 ترحيل إعدادات (فقد/أنواع)، G5 جداول جديدة وBackup، G9 أداء 3D على
أجهزة ضعيفة، G11 موثوقية منبه عبر قيود أندرويد، G2 تغيير تنقل يمس كل
شاشة، تضخم نطاق (38+52+3+14 بنداً): لا مجموعة تتوسع خارج جردها،
والبند غير الملوّن لا يدخل بالتبعية إلا مُعلَّماً «اعتماد».

## 6. جدول التقدّم — يتحدّث مع كل commit
| مجموعة | الحالة | Commit | ما أُنجز |
|---|---|---|---|
| G0 جرد وخط أساس | ✅ | (this commit) | G0-BASELINE.md: خريطة كود/إعدادات، قرار Kotlin، ما لن يتغير |
| G1 سجل الأقسام | ✅ | (this commit) | core/engines/sections + تسجيل كل الأقسام + route للشيتات؛ debug 0.56.0/vc67 |
| G2 هيكل وتنقل | ✅ | (this commit) | Main منتصف أكبر مرفوعة + 4 خانات/‏More، جانبي drawer/rail، Back/Stay-Exit، MT5/MT50، presets + تحرير كامل؛ debug 0.57.0/vc68 |
| G3 بحث وأوامر | ✅ | (this commit) | سجل أوامر `/` عربي/إنجليزي، بحث مجمّع/مفلتر يفتح كل الأنواع + أقسام مخفية؛ debug 0.58.0/vc69 |
| G4 محرك إعدادات | ✅ | (this commit) | schema/جرد 123 مفتاحاً، أسبقية 4 مستويات، جلسة Done/Cancel، بروفايلات G10، codec بأنواع وفية؛ التخزين لم يتحرك؛ debug 0.59.0/vc70 |
| G5 نموذج Workspace | ⏳ | — | |
| G6 Main مشترك | ⏳ | — | |
| G7 Dashboard | ⏳ | — | |
| G8 Orbit | ⏳ | — | |
| G9 Room مشهد | ⏳ | — | |
| G10 Room أثاث وتفاعل | ⏳ | — | |
| G11 Clock | ⏳ | — | |
| G12 تصميم عام | ⏳ | — | |
| G13 أسطح خارجية | ⏳ | — | |
| G14 تحقق وإغلاق | ⏳ | — | |
