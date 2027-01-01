# سجل أفكار Blife — Ideas Registry

> **الغرض:** ملف حيّ واحد يجمع كل الأفكار والتصميمات لكل جزء في Blife،
> عشان ما ننساش فكرة ولا نعيد بناءها من الصفر. الأفكار اللي هتيجي من
> المستخدم لاحقاً تتضاف هنا بنفس التنسيق.
>
> **علاقته بباقي الوثائق:** [FEATURES-BY-SECTION.md](FEATURES-BY-SECTION.md)
> فيه الموجود فعلاً والتحسينات المقترحة قبل كده — الملف ده **مش بيكررها**،
> بيشاور عليها وبيضيف أفكار جديدة فوقها (ما عدا عناصر بوابات Q1/Q11
> وقواعد الأتمتة، مذكورة هنا بعلامتها عشان ما تتنسيش). الأسئلة المفتوحة في
> [OPEN-QUESTIONS.md](OPEN-QUESTIONS.md) (Q1–Q12) لسه قرارات صاحب التطبيق.
>
> **قواعد ثابتة:** Blife offline-first، بدون INTERNET، البيانات على الجهاز.
> أي فكرة محتاجة شبكة/حساب/صلاحية حساسة متعلم عليها ❓ وتحتاج موافقة
> صريحة. إخفاء الواجهة لا يعطّل الميزة. Notes ≠ Ideas. أربع مستويات
> إعدادات وثلاث نطاقات للصفحة زي ما هي.

## إزاي تستخدم الملف ده

| العلامة | المعنى |
|---|---|
| 💡 | فكرة جديدة لسه ما اتنفذتش |
| ✅ | موجودة فعلاً في التطبيق |
| 🔨 | قيد التنفيذ / مخططة في الـ Roadmap |
| ❓ | تحتاج موافقة صاحب التطبيق قبل أي تنفيذ |
| 🚫 | مرفوضة أو مؤجلة بقرار سابق (مكتوب السبب) |

| وسم المصدر | المعنى |
|---|---|
| [مني] | فكرة أصلية من تصميم Blife نفسه |
| [من تطبيق: X] | نمط مستوحى من تطبيق آخر (فكرة/نمط، مش نسخ تصميم) |
| [ربط بين الأقسام] | قيمتها في وصل قسمين أو أكتر ببعض |
| [من المستخدم] | من صاحب التطبيق — مكانه محجوز، هيتعبّى لما يبعت أفكاره |

**الأولوية:** عالية / متوسطة / منخفضة — تقدير تقريبي لقيمة الفكرة.
**الجهد:** صغير (أيام) / متوسط (أسبوع-أسبوعين) / كبير (أكتر، أو يمس البيانات).
**المحركات (Engines):** Search / Relations / Settings / Automation /
Notification / Data & Storage / Security / UI & Layout / Sync & Transfer —
حسب [ENGINES.md](ENGINES.md).

---

## 1. المهام واليوم — Tasks / Today

**الموجود:** قائمة اليوم (متأخر/مميز/مواعيد/مهام/عادات/بكرة)، إدخال سريع
بلغة طبيعية عربي+إنجليزي، One Thing، تأجيل لبكرة، إغلاق اليوم، نسخ اليوم،
منحنى 7 أيام، "ليه مش النهاردة؟" بعد 3 تأجيلات، تكرار ودورات وchecklist.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Time Blocking / تخطيط اليوم بالساعات** | اسحب مهمة على خط زمني لليوم فتاخد مدة ووقت بداية؛ تحذير لو خططت أكتر من طاقتك. بيحوّل "قائمة" لـ"خطة يوم واقعية" | [من تطبيق: Sunsama](https://aitoolswiki.com/blogs/motion-vs-sunsama) | Today ↔ Time/Pomodoro | UI, Automation | عالية/متوسط | 💡 |
| **Morning Planning Ritual / طقس تخطيط الصبح** | شاشة موجهة 3 خطوات: راجع امبارح، اختار مهام النهاردة، قدّر وقتها. بيقلل التشتت الصبح | [من تطبيق: Sunsama](https://appbreakup.com/compare/motion-vs-sunsama) | Today ↔ Review | UI, Notification | متوسطة/متوسط | 💡 |
| **Deadline vs Do Date / فرق بين "اعملها" و"آخر معاد"** | تاريخان منفصلان: يوم التنفيذ ويوم التسليم النهائي؛ تنبيه لو قرب الـdeadline ولسه ما بدأتش | [من تطبيق: Things 3](https://beancount.io/blog/2026/11/22/todoist-vs-things-vs-ticktick-task-manager-founder-guide) | Tasks ↔ Roadmap | Data, Notification | عالية/صغير | 💡 |
| **Eisenhower Matrix / مصفوفة الأولويات** | عرض 2×2 (عاجل/مهم) بالسحب بين الأرباع، بيكشف المهام اللي بتاكل اليوم | [من تطبيق: TickTick](https://dev.to/guang_diyuzhi_74b0fec2c09/todoist-vs-things-3-vs-ticktick-which-actually-works-1c0n) | — | UI | متوسطة/صغير | 💡 |
| **Saved Filters / فلاتر محفوظة** | احفظ تركيبة فلتر (وسم+أولوية+قسم) كعرض دائم باسمه في الشريط الجانبي | [من تطبيق: Todoist](https://panbloom.com/blog/task-management-showdown-todoist-vs-ticktick-vs-things-3/) | Search | Search, UI | متوسطة/صغير | 💡 |
| **Task Templates / قوالب مهام** | مهمة متكررة الشكل (checklist جاهزة) تُستنسخ بضغطة، زي "تحضير سفر" (التكرار والدورات موجودين؛ الناقص قالب مسمّى يُستنسخ عند الطلب) | [مني] | Ideas, Projects | Data | متوسطة/صغير | 💡 |
| **Energy Tag / وسم طاقة** | كل مهمة: طاقة عالية/منخفضة؛ Today يقترح حسب وقت اليوم ونوم امبارح — **مستبعدة حالياً**: التخطيط بالطاقة (energy-based planning) مستبعد بقرار سابق، تحتاج إعادة فتح من صاحب التطبيق | [ربط بين الأقسام] | Sleep ↔ Tasks | Automation, UI | متوسطة/صغير | ❓ |
| **Waiting For / في انتظار رد** | حالة للمهمة المعلقة على شخص، مع تذكير متابعة تلقائي بعد X أيام | [من تطبيق: GTD/Things](https://software-online-review.com/2026/11/09/best-to-do-list-and-personal-task-management-apps-in-2026-todoist-vs-ticktick-vs-things-3/) | People | Relations, Notification | متوسطة/صغير | 💡 |
| **Location Reminder / تذكير بالمكان** | تنبيه عند الوصول/المغادرة لمكان محفوظ — يحتاج صلاحية موقع | [من تطبيق: Todoist] | People | Notification | منخفضة/متوسط | ❓ |
| **Auto-Schedule / جدولة تلقائية كاملة** | التطبيق يوزع المهام على الفراغات لوحده ويعيد الترتيب — قوي لكنه ياخد قرار اليوم منك | [من تطبيق: Motion](https://temporal.day/blog/sunsama-vs-motion) | Calendar | Automation | منخفضة/كبير | ❓ |

## 2. العادات — Habits

**الموجود:** قائمة عادات، streak وأفضل streak والتزام 30 يوم، جداول
يومية/أسبوعية، بتظهر في Today، سياسة للفائت.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Habit Strength Score / درجة قوة العادة** | بدل ما الـstreak يتصفر بيوم فائت، درجة تنقص شوية وترجع بسرعة — أرحم وأصدق نفسياً | [من تطبيق: Loop](https://effortkeeper.com/insights/what-habit-apps-do-when-you-miss-a-day) | Insights | Data, UI | عالية/صغير | 💡 |
| **Skip / Vacation Mode / تخطي وإجازة** | يوم راحة مقصود أو فترة إجازة تحفظ الـstreak بدون كذب على البيانات | [من تطبيق: Streaks](https://www.doeveryday.app/compare) | — | Data | عالية/صغير | 💡 |
| **2-Day Rule / قاعدة اليومين** | يوم فائت واحد مسموح لو عملتها تاني يوم، اختيارية لكل عادة | [من تطبيق: Streaks](https://honesthabitsapp.com/blog/habit-tracker-that-doesnt-reset) | — | Data | متوسطة/صغير | 💡 |
| **Measurable Habits / عادات قابلة للقياس** | هدف رقمي (صفحات/دقائق/مرات) بدل نعم/لا فقط، مع تقدم جزئي | [من تطبيق: Loop](https://www.openhabittracker.net/habit-tracker-comparison.html) | Sheets | Data, UI | متوسطة/متوسط | 💡 |
| **Habit Stacking / ربط عادة بعادة** | "بعد القهوة أقرأ 10 دقائق" — العادة التانية تظهر كتذكير بعد إتمام الأولى | [مني] | Tasks | Automation, Notification | متوسطة/صغير | 💡 |
| **Negative Habits / عادات للإقلاع** | تتبع "أيام بدون X" مع زر انتكاسة يسجل السبب بدون جلد ذات | [مني] | Review | Data, UI | متوسطة/صغير | 💡 |
| **Heatmap Calendar / خريطة حرارية** | سنة كاملة مربعات ملونة لكل عادة — أقوى محفز بصري (خريطة Insights العامة 12 أسبوع موجودة؛ الناقص لكل عادة لوحدها) | [من تطبيق: Loop/HabitKit](https://habbit-asset.web.app/blog/best-habit-tracker-apps) | Insights | UI | متوسطة/صغير | 💡 |
| **Gamification خفيفة / نقاط ومستوى** | نقاط خبرة على الإتمام تفتح ألوان/أيقونات — بدون لعبة كاملة ولا صحة تنقص | [من تطبيق: Habitica](https://habbit-asset.web.app/blog/best-habit-tracker-apps) | Achievements | UI, Data | منخفضة/متوسط | ❓ |

## 3. الأفكار والأهداف — Ideas / Goals / To-do / Done

**الموجود:** رف مجموعات، Board بالحالة، Done archive، ثلاث واجهات
(سطر واحد/To-do/مستند كامل)، تفاصيل وترقية وتحويل لملاحظة، Goals+milestones.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Idea Incubation / حضانة الأفكار** | فكرة خام ترجع لك بعد 7/30 يوم بسؤال "لسه حلوة؟" — تمنع موت الأفكار في الرف (تذكير يدوي للفكرة موجود؛ الناقص الرجوع التلقائي) | [مني] | Notification | Automation | عالية/صغير | 💡 |
| **Idea Scoring / تقييم سريع** | أثر/جهد/حماس بثلاث منزلقات، والرف يرتب بـ"الأعلى قيمة" — مكمل لقسم Ranking | [ربط بين الأقسام] | Ranking | UI, Data | متوسطة/صغير | 💡 |
| **Random Idea / فكرة عشوائية** | زر يطلع فكرة قديمة عشوائية للمراجعة أو الإلهام | [من تطبيق: Obsidian Random Note](https://toolvaults.net/guides/best-note-taking-apps-2026/) | Notes | UI | منخفضة/صغير | 💡 |
| **Goal Progress from Data / تقدم الهدف من البيانات** | هدف مربوط بعدّاد حقيقي: عادة، صف في Sheet، خطوات Roadmap — النسبة تتحدث لوحدها | [ربط بين الأقسام] | Habits, Sheets, Roadmap | Relations, Automation | عالية/متوسط | 💡 |
| **Idea → Project Wizard / معالج التحويل** | تحويل فكرة لمشروع بخطوات مقترحة من عناوين الـchecklist داخلها | [مني] | Projects, Tasks | Relations | متوسطة/متوسط | 💡 |
| **Stale Ideas Review / مراجعة الراكد** | قائمة "ما اتلمستش من 90 يوم": احتفظ/أرشف/امسح بقرار سريع واحد واحد | [مني] | Done | UI | متوسطة/صغير | 💡 |

## 4. الملاحظات — Notes

**الموجود:** محرر بلوكات متعدد الصفحات، Slash ×24، @mentions حية، جداول
بدمج وألوان، قص صور، toggles متداخلة، Smart Colors وpalettes، Reading
Mood، تاريخ نسخ، Inbox، تصدير MD/PDF، ثيمات بفئات.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Backlinks Panel / لوحة الروابط الراجعة** | تحت كل ملاحظة: "مين ذاكرني؟" من كل الأقسام — الشبكة موجودة أصلاً بالـmentions، دي واجهتها (Related Items وبحث الـmentions موجودين؛ الناقص لوحة "مين ذاكرني" نفسها) | [من تطبيق: Obsidian](https://www.best-app.io/articles/best-note-taking-apps) | كل الأقسام | Relations, Search | عالية/متوسط | 💡 |
| **Graph View / خريطة العلاقات** | رسم بصري لعلاقات الملاحظات والأشخاص والمشاريع، بفلترة حسب النوع (تشمل Relationship Map في §7 كحالة خاصة بالأشخاص — ما تتبنيش مرتين) | [من تطبيق: Obsidian](https://www.apppicked.com/en/blog/notion-vs-obsidian-vs-bear-note-taking-app-comparison) | People, Projects | Relations, UI | متوسطة/كبير | 💡 |
| **Daily Note / ملاحظة اليوم** | ملاحظة بتاريخ اليوم تتفتح بضغطة من Today، قالبها قابل للتخصيص (قالب Journal موجود؛ الناقص الربط بتاريخ اليوم والفتح من Today) | [من تطبيق: Obsidian/Logseq](https://toolvaults.net/guides/best-note-taking-apps-2026/) | Today, Review | UI, Data | عالية/صغير | 💡 |
| **Smart Folders / مجلدات ذكية** | مجموعة افتراضية بقاعدة (وسم/تاريخ/فيه جدول/فيه mention لشخص) تتحدث لوحدها | [من تطبيق: Apple Notes/Bear](https://www.best-app.io/articles/best-note-taking-apps) | Search | Search, UI | متوسطة/متوسط | 💡 |
| **Nested Tags / وسوم متداخلة** | `#دراسة/ألماني/قواعد` شجرة وسوم تتصفح وتتفلتر بأي مستوى | [من تطبيق: Bear](https://www.logicalrefer.com/articles/best-note-taking-apps-2026/) | Ideas, Tasks | Search, Data | متوسطة/متوسط | 💡 |
| **Note Templates Gallery / معرض قوالب** | قوالب جاهزة (اجتماع، محاضرة، مراجعة كتاب، وصفة) بمتغيرات تاريخ/شخص — **موجود جزئياً**: 6 قوالب صفحات جاهزة في الإعدادات؛ الناقص معرض وقوالب يحفظها المستخدم ومتغيرات | [من تطبيق: Notion](https://www.logicalrefer.com/articles/best-note-taking-apps-2026/) | People | Data, UI | متوسطة/صغير | ✅ جزئياً |
| **OCR Search / بحث داخل الصور** | نص الصور المرفقة يبقى قابل للبحث محلياً — يحتاج محرك OCR على الجهاز | [من تطبيق: Bear/Apple Notes](https://www.best-app.io/articles/best-note-taking-apps) | Search | Search | متوسطة/كبير | ❓ |
| **Handwriting / كتابة ورسم حر** | بلوك رسم بالقلم/الإصبع مع ألوان Smart Colors — Samsung Notes style | [من تطبيق: Samsung Notes] | — | UI, Data | متوسطة/كبير | ❓ |
| **Locked Note / ملاحظة مقفولة** | ملاحظة واحدة محمية ببصمة فوق قفل التطبيق، محتواها مشفر — قرار أمان جنب Q6 (قفل التطبيق/الخزنة)، يحتاج موافقة | [من تطبيق: Bear/Apple Notes](https://www.best-app.io/articles/best-note-taking-apps) | Vault | Security | متوسطة/متوسط | ❓ |
| **Word Count & Goals / عدّاد كلمات وهدف** | كلمات/حروف/وقت قراءة، وهدف جلسة كتابة بشريط تقدم | [من تطبيق: Bear] | Pomodoro | UI | منخفضة/صغير | 💡 |
| **Embed Sheet View / تضمين عرض Sheet** | بلوك يعرض صفوف Sheet مفلترة حية جوه الملاحظة، تعديلها يرجع للأصل (دي حالة الـSheet من Smart Blocks في §16 — تتبني مرة واحدة؛ mention بمعاينة موجود أصلاً) | [ربط بين الأقسام] | Sheets | Relations, UI | عالية/كبير | 💡 |
| **Code Blocks / بلوكات كود** | 🚫 مرفوضة ومنفّذة: بقرار المالك 2026-12-31 "شيل تنسيق الكود من المحرر خالص" اتشال زر </> وتنسيق inline code وبلوكات ``` واقتران الباكتيك نهائياً (0.55.3)؛ أي باكتيك موجود في ملاحظات قديمة بيظهر حرفياً كنص عادي من غير ما يضيع حرف | — | — | — | — | 🚫 |

## 5. الجداول — Sheets

**الموجود:** نماذج وقوالب، 22 نوع خلية، صيغ، قواعد شرطية، عروض
Grid/Board/Gallery/Timeline، تاريخ نسخ، BCSV v3 وCSV بمعاينة.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Rollup & Lookup / تجميع من جدول تاني** | عمود يجمع/يجلب قيمة من Sheet مرتبط (مجموع مصاريف شخص، عدد مهام مشروع) | [من تطبيق: Airtable](https://toolstack.io/tools/airtable) | People, Projects | Relations, Data | عالية/متوسط | 💡 |
| **Form View / نموذج إدخال** | عرض نموذج سؤال-سؤال لإدخال صف جديد بسرعة على الموبايل بدل الشبكة | [من تطبيق: Airtable](https://www.aiignitions.com/airtable) | — | UI | عالية/متوسط | 💡 |
| **Calendar & Gantt Views / تقويم وجانت** | صفوف بتاريخ تتعرض تقويم أو خط زمني بتبعيات | [من تطبيق: Airtable](https://lowcodedevs.com/tools/airtable) | Tasks, Roadmap | UI | متوسطة/متوسط | 💡 |
| **Dashboard Blocks / لوحة مؤشرات** | أرقام كبيرة ورسوم من أي Sheet تتجمع في شاشة واحدة قابلة للتخصيص (تتقاطع مع Dashboard Home في §16 — ودجت واحدة تخدم الاتنين) | [من تطبيق: Airtable Interfaces](https://www.salesopstools.com/tools/airtable/) | Insights | UI, Data | متوسطة/كبير | 💡 |
| **Row Reminders / تذكير من صف** | عمود تاريخ + قاعدة "قبلها بيوم" تولّد تذكير/مهمة تلقائياً | [ربط بين الأقسام] | Tasks, Notification | Automation | عالية/متوسط | 💡 |
| **Barcode/QR Cell / خلية باركود** | مسح كاميرا يملأ خلية (مخزون، كتب) — صلاحية كاميرا | [مني] | — | UI | منخفضة/متوسط | ❓ |
| **Pivot Summary / ملخص محوري** | تجميع سريع: مجموع/عدد حسب قيمة عمود، بدون صيغ | [من تطبيق: Sheets/Airtable] | Expenses | Data, UI | متوسطة/متوسط | 💡 |
| **Sheet Automations / قواعد تلقائية** | "لما الحالة تبقى تم، انقل الصف واعمل مهمة متابعة" — فوق محرك Automation، ونفس بوابة Rule Builder في §15 (قرار صاحب التطبيق) | [من تطبيق: Airtable](https://100xfounder.com/startup/airtable/) | Tasks | Automation | متوسطة/كبير | ❓ |

## 6. الأعمال والمشاريع — Works / Projects

**الموجود:** رف بحالة وغلاف، تفاصيل بخطوات وأعضاء، ملاحظات مشروع،
Related Items.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Project Health / صحة المشروع** | مؤشر واحد: تقدم الخطوات + آخر نشاط + مهام متأخرة = أخضر/أصفر/أحمر | [مني] | Tasks | Automation, UI | عالية/صغير | 💡 |
| **Milestones Timeline / خط معالم** | معالم بتاريخ على خط زمني، تظهر في Today قبلها | [من تطبيق: Things/Areas] | Today, Roadmap | UI, Notification | متوسطة/متوسط | 💡 |
| **Project Templates / قوالب مشاريع** | هيكل خطوات جاهز لنوع مشروع متكرر | [مني] | Ideas | Data | متوسطة/صغير | 💡 |
| **Time Budget / ميزانية وقت** | ساعات مخططة مقابل مسجلة من Time/Pomodoro، تنبيه عند التجاوز | [ربط بين الأقسام] | Time, Pomodoro | Data, UI | متوسطة/صغير | 💡 |
| **Project Journal / يوميات المشروع** | سجل تلقائي: خطوة خلصت، ملاحظة اتضافت، عضو انضم — ذاكرة المشروع | [ربط بين الأقسام] | Notes, People | Relations, Data | متوسطة/متوسط | 💡 |
| **Kanban across Projects / لوحة كل المشاريع** | كل الخطوات من كل المشاريع في Board واحد بالحالة | [من تطبيق: Trello/Airtable](https://www.atablelist.com/blog/en/9df2ffdc_fed7_4042_b2dd_70bb0b821c44) | Tasks | UI | متوسطة/متوسط | 💡 |

## 7. الأشخاص والملف الشخصي — People / Profile / Pets

**الموجود:** دفتر أشخاص (صورة، وسوم علاقات ملونة، عمر، ديون، روابط
Roadmap)، صفحة شخص، ملفك الشخصي + هجري + حيوانات أليفة.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Keep-in-Touch Cadence / إيقاع التواصل** | لكل شخص: "كلّمه كل شهر" — تنبيه لما يعدي المعاد من آخر تواصل مسجل | [من تطبيق: Monica](https://www.selfhostedguides.com/monica-personal-crm/) | Tasks | Automation, Notification | عالية/صغير | 💡 |
| **Interaction Log / سجل تفاعلات** | مكالمة/قعدة/رسالة بتاريخ وملخص، يظهر في Timeline الشخص | [من تطبيق: Monica](https://fossshelf.com/tools/monica) | Notes | Relations, Data | عالية/متوسط | 💡 |
| **Important Dates / تواريخ مهمة** | عيد ميلاد/ذكرى/مناسبات بتذكير قبلها بأيام قابلة للضبط، هجري وميلادي (عيد الميلاد محفوظ ويتعرض بالعمر والهجري؛ الناقص التذكير وباقي التواريخ) | [من تطبيق: Monica](https://www.monicahq.com/en/compare/monica-vs-mesh/) | Today | Notification | عالية/صغير | 💡 |
| **Gift Ideas / أفكار هدايا** | قائمة هدايا لكل شخص تتجمع طول السنة وتظهر قبل المناسبة | [من تطبيق: Monica](https://staging.getdex.com/blog/monica-review) | Expenses, Debts | Data, UI | متوسطة/صغير | 💡 |
| **How We Met + Details / إزاي اتعرفنا وتفاصيل** | حقول حرة منظمة: شغل، أكل بيحبه، أسماء أولاده/حيواناته | [من تطبيق: Monica](https://idmo.app/p/monica) | — | Data | متوسطة/صغير | 💡 |
| **Relationship Map / خريطة علاقات** | مين يعرف مين بصرياً حوالين شخص، عيلة/شغل/أصحاب (حالة خاصة من Graph View في §4) | [من تطبيق: Monica](https://www.selfhostedguides.com/monica-personal-crm/) | Graph | Relations, UI | متوسطة/كبير | 💡 |
| **Life Events / أحداث حياة** | حدث واحد (فرح، مولود، نقل) يظهر في Timeline كل المشاركين | [من تطبيق: Monica](https://www.monicahq.com/en/compare/monica-vs-mesh/) | Notes, Review | Relations | متوسطة/متوسط | 💡 |
| **Pet Care Log / سجل رعاية الحيوان** | تطعيمات/أكل/وزن/بيطري بتذكيرات دورية | [مني] | Tasks | Notification | منخفضة/صغير | 💡 |
| **Contacts Import / استيراد جهات الاتصال** | جلب من دفتر الهاتف باختيار يدوي — صلاحية حساسة | [من تطبيق: Monica CardDAV] | — | Data | منخفضة/متوسط | ❓ |

## 8. خرائط الطريق — Roadmap

**الموجود:** خرائط بلوكات بأسهم AND/OR وميداليات ونقاط تفتيش، خطوط
بأنواع وأوزان، ربط أشخاص وحصة لكل شخص، تصدير `.blr`، قابلة للذكر.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Critical Path / المسار الحرج** | تظليل أطول سلسلة تبعيات تحدد زمن الخطة كله | [من تطبيق: Gantt/Airtable](https://www.atablelist.com/blog/en/9df2ffdc_fed7_4042_b2dd_70bb0b821c44) | Projects | UI, Data | متوسطة/متوسط | 💡 |
| **Roadmap Templates / قوالب خرائط** | تعلم لغة، لياقة، مشروع تخرج — هيكل جاهز يتعدل | [مني] | Memorization | Data | عالية/صغير | 💡 |
| **Daily Next Step / خطوة النهاردة** | الخريطة تقترح بلوك واحد جاهز للبدء يظهر في Today | [ربط بين الأقسام] | Today, Tasks | Automation | عالية/متوسط | 💡 |
| **Progress Snapshot / لقطة تقدم** | صورة/ملخص تقدم الخريطة بتاريخ، مقارنة شهر بشهر | [مني] | Insights | Data, UI | منخفضة/صغير | 💡 |
| **Block → Flashcards / من بلوك لبطاقات** | خطوط بلوك تعليمي تتحول بطاقات Memorization تلقائياً | [ربط بين الأقسام] | Memorization | Relations | متوسطة/متوسط | 💡 |

## 9. التواصل والنقل — Connect / Transfer

**الموجود:** نقل بلوتوث بين جهازين بكود 6 أرقام وموافقة مزدوجة وCRC32،
كتالوج Notes/Ideas/Persons/Roadmaps. (إصلاحات الصدق في FEATURES §9.)

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **QR Pairing / اقتران بـQR** | بدل كتابة الكود، مسح QR يبدأ الجلسة — أسرع وأقل غلط، لكن يحتاج صلاحية كاميرا | [مني] | — | Sync & Transfer | متوسطة/صغير | ❓ |
| **Share Pack / حزمة مشاركة** | اختار عناصر من أقسام مختلفة في حزمة واحدة باسم، تنتقل أو تتصدر ملف — **موجود جزئياً**: اختيار متعدد الأقسام والنقل بالبلوتوث شغالين (Notes/Ideas/Persons/Roadmaps)؛ الناقص اسم الحزمة وتصديرها ملف | [ربط بين الأقسام] | كل الأقسام | Sync & Transfer | عالية/متوسط | ✅ جزئياً |
| **Transfer History / سجل النقل** | مين بعت إيه إمتى، مع إمكانية التراجع عن استيراد | [مني] | Data | Data | متوسطة/صغير | 💡 |
| **Wi-Fi Direct / نقل أسرع** | ملفات كبيرة بالواي فاي المباشر بدل بلوتوث البطيء | [مني] | — | Sync & Transfer | متوسطة/كبير | ❓ |
| **Vault over Bluetooth / نقل الخزنة** | — | — | Vault | Security | — | ❓ قرار في Q9 |

## 10. الغرف الجانبية — Memorization / Ranking / Important / Debts

**الموجود:** مجموعات حفظ بعدّاد تقدم (أنجزت/المطلوب) ونسبة — **لا بطاقات وجه/ظهر ولا جدولة مراجعة أصلاً**، فأفكار البطاقات تحت (FSRS/Cloze/صوت/توقع) تحتاج بناء نموذج البطاقة أولاً وجهدها المكتوب بعد الأساس ده. وكمان: ترتيب بنقاط ومزايا/عيوب، بطاقات
مهمة بتعرف على روابط، ديون باتجاهين بصافي وإجمالي جارٍ.

### الحفظ — Memorization

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **FSRS Scheduler / جدولة ذكية** | نموذج ذاكرة (صعوبة/ثبات/قابلية استرجاع) وهدف احتفاظ تختاره — مراجعات أقل لنفس الحفظ | [من تطبيق: Anki](https://www.nextlang.co/how-to/anki-fsrs-explained) | — | Data | عالية/متوسط | 💡 |
| **Cloze Cards / بطاقات إكمال** | جملة فيها فراغ، الإجابة مخفية — أقوى للغات والقواعد (بعد نموذج البطاقة) | [من تطبيق: Anki] | Notes | UI, Data | عالية/متوسط | 💡 |
| **Image Occlusion / إخفاء في صورة** | غطّي أجزاء صورة واسأل عنها (تشريح، خريطة، مخطط) | [من تطبيق: Anki] | Notes | UI | متوسطة/متوسط | 💡 |
| **Review Forecast / توقع المراجعات** | رسم: كام بطاقة مستحقة كل يوم جاي، عشان ما تتفاجئش بكومة | [من تطبيق: Anki Stats](https://docs.ankiweb.net/manual/stats) | Today | UI, Data | متوسطة/صغير | 💡 |
| **Cards from Notes / بطاقات من ملاحظة** | علّم سطر في ملاحظة يبقى بطاقة، ويرجع لمصدره | [ربط بين الأقسام] | Notes | Relations | عالية/متوسط | 💡 |
| **Deck Import/Export / استيراد مجموعات** | صيغة مفتوحة موثقة لتبادل المجموعات (مش .apkg بالضرورة) | [من تطبيق: Anki] | Connect | Sync & Transfer | متوسطة/متوسط | 💡 |
| **Audio Cards / بطاقات صوتية** | تسجيل نطق على البطاقة، تشغيل عند القلب — يحتاج صلاحية ميكروفون ونموذج بطاقة | [من تطبيق: Anki] | — | Data | متوسطة/صغير | ❓ |

### الترتيب — Ranking

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Pairwise Ranking / مقارنة ثنائية** | "أ ولا ب؟" متكررة تبني ترتيب أدق من النقاط المباشرة | [مني] | Ideas | UI, Data | متوسطة/صغير | 💡 |
| **Weighted Criteria / معايير موزونة** | كل معيار له وزن، والنتيجة شرحها باين | [مني] | Sheets | Data | متوسطة/صغير | 💡 |
| **Ranking → Decision Note / توثيق القرار** | النتيجة تتصدر ملاحظة بقرارها وأسبابها وتاريخها | [ربط بين الأقسام] | Notes | Relations | منخفضة/صغير | 💡 |

### المهم — Important

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Expiry Watch / مراقبة انتهاء** | بطاقة مهمة بتاريخ انتهاء (رخصة، اشتراك، ضمان) تنبه قبلها | [ربط بين الأقسام] | Notification, Vault | Automation | عالية/صغير | 💡 |
| **Quick Actions / إجراءات سريعة** | اتصال/رسالة/فتح/نسخ من البطاقة مباشرة بضغطة — **موجود جزئياً**: اتصال وبريد وفتح رابط ونسخ البطاقة شغالين بالتعرف التلقائي؛ الناقص رسالة ونسخ حقل لوحده | [مني] | People | UI | متوسطة/صغير | ✅ جزئياً |

### الديون — Debts

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Simplify Debts / تبسيط الديون** | مجموعة أشخاص مديونين لبعض: أقل عدد تحويلات يصفّي الكل | [من تطبيق: Splitwise](https://play.google.com/store/apps/details?id=com.Splitwise.SplitwiseMobile&gl=DE) | People | Data | عالية/متوسط | 💡 |
| **Split Expense / تقسيم مصروف** | مصروف واحد يتقسم بالتساوي/نسب/حصص ويولّد الديون تلقائياً | [من تطبيق: Splitwise](https://vectree.io/pdf/c/splitwise) | Expenses, People | Data | عالية/متوسط | 💡 |
| **Settle Up Record / تسجيل التسوية** | دفعة تسوية بتاريخ وطريقة، والصافي يتحدث فوراً (علامة "اتسدد" موجودة؛ الناقص سجل دفعات جزئية) | [من تطبيق: Splitwise](https://www.androidpolice.com/i-stopped-fighting-with-my-roommates-the-moment-i-started-using-these-apps/) | Expenses | Data | متوسطة/صغير | 💡 |
| **Debt Reminder (gentle) / تذكير لطيف** | تذكير لنفسك تتابع، وصياغة رسالة جاهزة تبعتها بنفسك — التطبيق ما يبعتش | [مني] | People | Notification | متوسطة/صغير | 💡 |
| **Multi-Currency / عملات متعددة** | دين بعملة غير الأساسية بسعر يدوي محفوظ مع العملية | [من تطبيق: Splitwise] | Expenses | Data | منخفضة/متوسط | 💡 |

## 11. تتبع الحياة — Sleep / Expenses / Time / Pomodoro / Achievements / Review / Insights

**الموجود:** سجل نوم ورسم 7/30 يوم، مصاريف بميزانيات وفئات، جلسات وقت
مرتبطة بمهمة/مشروع، Pomodoro يسجل في الوقت، إنجازات، مراجعة يومية،
Insights بخريطة حرارية وإحصاءات أسبوعية.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Sleep Debt / دين النوم** | رقم واحد: ناقصك كام ساعة نوم آخر أسبوعين، وميعاد نوم مقترح الليلة | [من تطبيق: RISE/AutoSleep](https://productivity-apps.com/apps/compare/alternatives/rise) | Tasks, Habits | Data, UI | عالية/صغير | 💡 |
| **Wind-Down Reminder / تذكير التهدئة** | قبل النوم بساعة: اقفل اليوم، راجع بكرة، خفف إضاءة | [من تطبيق: RISE](https://bytvio.com/blog/best-apps-for-sleep-tracking/) | Review | Notification | متوسطة/صغير | 💡 |
| **Smart Alarm / منبه ذكي** | صحيان في نافذة نوم خفيف — يحتاج تتبع حركة/ميكروفون طول الليل | [من تطبيق: Sleep as Android](https://productivity-apps.com/apps/sleep-as-android) | Sleep | Notification | منخفضة/كبير | ❓ |
| **Zero-Based Budget / ميزانية صفرية** | كل جنيه له وظيفة في ظرف، والفائض يترحل — فوق الميزانيات الحالية | [من تطبيق: YNAB](https://confidentbudget.com/compare/splitwise-and-ynab/) | Debts | Data, UI | متوسطة/متوسط | 💡 |
| **Recurring Expenses / مصاريف متكررة** | اشتراكات وفواتير دورية تتسجل وتتنبه قبل الخصم — **الاشتراكات مستبعدة بقرار سابق** (deliberately not built)، تحتاج إعادة فتح من صاحب التطبيق | [مني] | Important | Automation | عالية/صغير | ❓ |
| **Receipt Photo / صورة إيصال** | صورة مع المصروف، وتجميع شهري للفئة | [من تطبيق: Splitwise] | Sheets | Data | متوسطة/صغير | 💡 |
| **Focus Garden / حديقة تركيز** | كل جلسة Pomodoro تزرع عنصر بصري يكبر — تحفيز بدون نقاط تنافسية | [من تطبيق: Forest](https://productivity-apps.com/apps/compare/focus-to-do-vs-forest) | Achievements | UI | متوسطة/متوسط | 💡 |
| **Estimated vs Actual / تقدير مقابل فعلي** | قدّر جلسات المهمة، وقارن باللي حصل — تتعلم تقديرك مع الوقت | [من تطبيق: Focus To-Do](https://productivity-apps.com/apps/compare/focus-keeper-vs-focus-to-do-vs-forest) | Tasks, Time | Data, UI | عالية/صغير | 💡 |
| **Distraction Log / سجل تشتت** | زر أثناء التركيز: "اتشتت ليه؟" وملخص أنماط آخر الأسبوع | [من تطبيق: Engross](https://productivity-apps.com/apps/compare/engross-vs-focus-to-do-vs-forest) | Insights | Data | متوسطة/صغير | 💡 |
| **On This Day / في مثل هذا اليوم** | ذكريات من ملاحظات ومراجعات وإنجازات نفس التاريخ في سنين فاتت | [من تطبيق: Day One](https://productivity-apps.com/apps/day-one-journal) | Notes, Review | Search, UI | عالية/صغير | 💡 |
| **Journal Prompts / أسئلة يومية** | سؤال تأمل يومي اختياري في المراجعة، مكتبة أسئلة عربي/إنجليزي | [من تطبيق: Day One](https://play.google.com/store/apps/details?id=com.dayoneapp.dayone&hl=en_CA) | Review, Notes | UI | متوسطة/صغير | 💡 |
| **Weekly Review Wizard / مراجعة أسبوعية موجهة** | خطوات: أنجزت إيه، اتعلمت إيه، أهداف الأسبوع الجاي من Goals (ملخص أسبوعي في Insights ومراجعة يومية موجودين؛ الناقص المعالج الموجه — ويتقاطع مع Weekly Life Report في §16) | [من تطبيق: Sunsama](https://choosemystack.com/compare/motion-vs-sunsama) | Goals, Insights | UI | عالية/متوسط | 💡 |
| **Correlation Insights / علاقات خفية** | "نومك أحسن في أيام التمرين" — ارتباطات محسوبة محلياً بين النوم والعادات والمزاج، بتحذير إنها ارتباط مش سبب | [مني] | Sleep, Habits | Data | متوسطة/كبير | 💡 |
| **Mood & Energy Log / مزاج وطاقة** | تسجيل سريع بضغطة في Today، يغذي الـInsights والارتباطات (تسجيل فقط؛ أي تخطيط/اقتراح بالطاقة مستبعد حالياً زي Energy Tag) | [مني] | Today, Sleep | Data, UI | متوسطة/صغير | 💡 |

## 12. الخزنة — Vault

**الموجود:** قفل بصمة/بيانات جهاز، FLAG_SECURE، قفل تلقائي، مسح حافظة
30 ثانية، مولد كلمات بقوة، AES-256-GCM، تصدير بعبارة سرية.
(الاستيراد وقفل التطبيق في FEATURES §12 وQ6.)

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Vault Health / صحة الخزنة** | تقرير محلي: كلمات ضعيفة/مكررة/قديمة وعناصر قربت تنتهي — بدون أي شبكة | [من تطبيق: 1Password Watchtower](https://forgepc.co.uk/versus/bitwarden-vs-1password) | — | Security, UI | عالية/متوسط | 💡 |
| **TOTP Authenticator / رموز تحقق** | رموز 2FA جوه الخزنة جنب الحساب، نسخ بضغطة | [من تطبيق: Bitwarden](https://zentechhub.com/bitwarden-vs-1password/) | — | Security | عالية/متوسط | 💡 |
| **Item Types / أنواع عناصر** | بطاقة، هوية، ملاحظة سرية، مفتاح API — حقول مناسبة لكل نوع | [من تطبيق: 1Password](https://productivity-apps.com/apps/compare/bitwarden-password-manager-vs-one-password) | Important | Security, Data | متوسطة/متوسط | 💡 |
| **Emergency Sheet / ورقة طوارئ** | ملخص مطبوع/ملف مشفر لشخص موثوق: إزاي يوصل لبياناتك لو حصلك حاجة | [مني] | People | Security | متوسطة/صغير | ❓ |
| **Travel Mode / وضع السفر** | إخفاء مؤقت لمجموعات خزنة مختارة لحد ما ترجع | [من تطبيق: 1Password](https://productivity-apps.com/apps/compare/bitwarden-password-manager-vs-dashlane-password-manager-vs-one-password) | — | Security | منخفضة/متوسط | ❓ |
| **Autofill Service / ملء تلقائي** | Blife يملأ كلمات السر في تطبيقات تانية — صلاحية وخدمة نظام حساسة | [من تطبيق: Bitwarden] | — | Security | متوسطة/كبير | ❓ |
| **Passkeys / مفاتيح مرور** | تخزين وإدارة passkeys — معقد ويحتاج دعم نظام | [من تطبيق: Bitwarden/1Password] | — | Security | منخفضة/كبير | ❓ |

## 13. الإعدادات والثيمات والمظهر — Settings / Themes / Appearance

**الموجود:** مركز إعدادات، Looks وجدولة ثيم ومتابعة الشمس، Smart Colors،
سياسة تاريخ النسخ، مفاتيح ميزات، اختصارات كتابة، سجل أعطال، حيوان مرافق.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Theme Gallery / معرض ثيمات جاهزة** | ثيمات مصممة جاهزة مع معاينة حية — **موجودة**: 5 Looks جاهزة (Blife/Paper/Midnight/Nile/Sand) + Looks محفوظة وثيمات ملاحظات بفئات؛ الناقص لو حبيت ثيمات أكتر بس | [مني] | Notes | UI, Settings | متوسطة/صغير | ✅ |
| **Per-Section Accent / لون مميز لكل قسم** | كل قسم له لونه في التبويبات والأيقونات، من Smart Colors (ألوان تولبار Notes/Ideas موجودة؛ الناقص باقي الأقسام والتبويبات) | [مني] | Main Tab | UI, Settings | متوسطة/صغير | 💡 |
| **Font Choices / اختيارات خط** | خطوط عربية مقروءة بأحجام مستقلة للواجهة والمحرر (sans/serif/mono موجودة في ثيمات المحرر؛ الناقص خطوط عربية وحجم واجهة مستقل) | [من تطبيق: Bear] | Notes | UI, Settings | متوسطة/متوسط | 💡 |
| **Settings Presets / أوضاع جاهزة** | "وضع دراسة/شغل/إجازة" يبدل مجموعة إعدادات وتبويبات مرة واحدة — بشرط ما يمسحش إعدادات الصفحات ولا يلخبط مستويات/نطاقات الإعدادات الأربعة/الثلاثة | [ربط بين الأقسام] | Main Tab | Settings, Automation | متوسطة/متوسط | 💡 |
| **What's New / إيه الجديد** | شاشة بعد كل تحديث تلخص الجديد وتربطه بمكانه في التطبيق | [مني] | — | UI | متوسطة/صغير | 💡 |

## 14. البحث — Search

**الموجود:** بحث عام LIKE في 6 أنواع + عناوين mentions، طيّ عربي، وبحث
محلي في أقسام. (توسيعه لكل الأنواع في FEATURES §14.)

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Command Palette / لوحة أوامر عامة** | بحث واحد يفتح أي عنصر أو ينفذ أي إجراء ("اعمل مهمة"، "افتح الخزنة") من أي شاشة | [من تطبيق: Notion/Obsidian] | كل الأقسام | Search, UI | عالية/متوسط | 💡 |
| **Recent & Pinned / أخير ومثبت** | آخر عناصر اتفتحت ومثبتة تظهر قبل ما تكتب حرف | [مني] | — | Search, UI | متوسطة/صغير | 💡 |
| **Search Operators / عوامل بحث** | `نوع:ملاحظة وسم:دراسة قبل:2026` للي عايز دقة | [من تطبيق: Obsidian/Anki] | — | Search | منخفضة/متوسط | 💡 |
| **Voice Search / بحث صوتي** | إملاء البحث بصوتك عربي/إنجليزي على الجهاز | [مني] | Capture | Search | منخفضة/متوسط | ❓ |

## 15. الأتمتة والإشعارات — Automation / Notifications

**الموجود:** تكرار وتدوير، تذكيرات مهام وأفكار، جدولة ثيم، قواعد شرطية،
التقاط تاريخ تلقائي، حفظ تلقائي. (موثوقية التذكير في ENGINES §4.)

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Rule Builder / منشئ قواعد** | "لو/إمتى/اعمل" بواجهة بسيطة فوق محرك الأتمتة، بقوالب جاهزة | [من تطبيق: Airtable Automations](https://toolstack.io/tools/airtable) | كل الأقسام | Automation | عالية/كبير | ❓ نطاقه Q في FEATURES §15 |
| **Digest Notification / ملخص مجمع** | إشعار واحد الصبح: مهام، عادات، تواريخ مهمة، بطاقات مستحقة — بدل سيل إشعارات | [مني] | Today | Notification | عالية/صغير | 💡 |
| **Quiet Hours / ساعات هدوء** | لا إشعارات غير عاجلة في أوقات النوم/الشغل، العاجل يعدي | [مني] | Sleep | Notification, Settings | متوسطة/صغير | 💡 |
| **Automation Run Log / سجل تشغيل** | كل قاعدة اشتغلت إمتى وعملت إيه، مع تراجع (مقترحة أصلاً في FEATURES §15 — دي نفس الفكرة، متشاور عليها هنا) | [مني] | Data | Automation, Data | متوسطة/متوسط | 💡 |

---

## 16. ربط الأقسام ببعض — Cross-Section Linking

دي أهم قيمة في Blife: الأقسام مش جزر. كل فكرة هنا قيمتها في الوصلة نفسها.

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Universal Capture Inbox / صندوق التقاط واحد** | زر واحد يرمي نص/صورة/رابط، وبعدين يتوزع: مهمة/فكرة/ملاحظة/مصروف بمساعدة قواعد بسيطة (Inbox الملاحظات والالتقاط السريع موجودين داخل التطبيق؛ الدخول من ويدجت/مشاركة = Q11 ❓) | [ربط بين الأقسام] | كل الأقسام | UI, Automation, Search | عالية/متوسط | 💡 |
| **Unified Timeline / خط زمني موحد** | كل اللي حصل في يوم/أسبوع من كل الأقسام في شريط واحد: مهام خلصت، عادات، مصاريف، ملاحظات، تفاعلات أشخاص | [ربط بين الأقسام] | كل الأقسام | Relations, Data, UI | عالية/متوسط | 💡 |
| **Person 360 / صفحة شخص شاملة** | كل حاجة تخص شخص في مكان واحد: مهام، ديون، ملاحظات مذكور فيها، مشاريع، تواريخ، هدايا | [ربط بين الأقسام] | People ↔ الكل | Relations, Search | عالية/متوسط | 💡 |
| **Smart Blocks / بلوكات حية في الملاحظات** | بلوك يعرض بيانات حية: مهام اليوم، تقدم هدف، صفوف Sheet، عادة الأسبوع — الملاحظة تبقى لوحة متابعة (تشمل Embed Sheet View في §4) | [ربط بين الأقسام] | Notes ↔ Tasks/Sheets/Goals | Relations, UI | عالية/كبير | 💡 |
| **Mention Everywhere / ذكر في كل مكان** | @mentions تشتغل في المهام والمصاريف والمراجعة والبطاقات (شغالة أصلاً في Notes وIdeas بنفس المحرر؛ الناقص باقي الأقسام) | [ربط بين الأقسام] | كل الأقسام | Relations | عالية/متوسط | 💡 |
| **Convert Anything / تحويل أي عنصر** | مهمة↔فكرة↔ملاحظة↔خطوة مشروع↔بطاقة حفظ، مع الحفاظ على الروابط والتاريخ (موجود: Inbox→مهمة/فكرة/مشروع وفكرة→ملاحظة؛ الناقص باقي الاتجاهات) | [ربط بين الأقسام] | Tasks, Ideas, Notes, Projects | Relations, Data | متوسطة/متوسط | 💡 |
| **Dashboard Home / لوحة رئيسية قابلة للتركيب** | Main Tab يتركب من ودجت داخلية: One Thing، عادات، دين نوم، بطاقات مستحقة، On This Day (تتقاطع مع Dashboard Blocks في §5) | [ربط بين الأقسام] | Main Tab ↔ الكل | UI, Settings | عالية/كبير | 💡 |
| **Weekly Life Report / تقرير أسبوعي** | ملخص مولّد محلياً: إنجاز، عادات، نوم، مصاريف، تركيز — يتحفظ ملاحظة (دي تقرير مولّد، وWeekly Review Wizard في §11 معالج تفاعلي — ما يتبنوش كأنهما فكرتين منفصلتين تماماً) | [ربط بين الأقسام] | Insights, Notes | Automation, Data | متوسطة/متوسط | 💡 |
| **Goal Tree / شجرة أهداف** | هدف كبير يتفرع أهداف صغيرة مربوطة بعادات ومهام وخرائط، والتقدم يطلع لفوق | [ربط بين الأقسام] | Goals, Roadmap, Habits | Relations | متوسطة/كبير | 💡 |
| **Contextual Suggestions / اقتراحات سياقية** | وانت بتكتب ملاحظة عن شخص، يقترح ربطه؛ مهمة فيها تاريخ يقترح تذكير — قواعد محلية شفافة تقدر تقفلها | [مني] | Notes, Tasks | Automation, Relations | متوسطة/متوسط | 💡 |
| **Trash & Undo Everywhere / سلة وتراجع عام** | حذف أي عنصر يروح سلة 30 يوم، وتراجع فوري بعد أي حذف | [مني] | كل الأقسام | Data, UI | عالية/متوسط | 💡 |
| **Archive Everything / أرشفة عامة** | أرشفة موحدة لأي عنصر: يختفي من القوائم، يفضل في البحث والتاريخ (Done archive للأفكار وأرشفة Inbox موجودين؛ الناقص تعميمها — إخفاء من القائمة مش تعطيل للميزة) | [مني] | كل الأقسام | Data, Search | متوسطة/متوسط | 💡 |

### مصفوفة وصلات مقترحة (مين يكلم مين)

| من ↓ إلى → | Tasks | Notes | People | Sheets | Money | Habits | Roadmap |
|---|---|---|---|---|---|---|---|
| **Tasks** | — | ملاحظة مهمة | Waiting For | صف يبقى مهمة | — | عادة من مهمة | خطوة النهاردة |
| **Notes** | استخراج مهام من checklist | Backlinks | @mention + Person 360 | Embed View | — | — | بلوك من ملاحظة |
| **People** | مهام متابعة | Timeline | Relationship Map | Rollup ديون | Split Expense | — | حصة شخص |
| **Sheets** | Row Reminders | Smart Block | Lookup | Rollup | Pivot مصاريف | عادة قابلة للقياس | تقدم من صف |
| **Money** | مهمة دفع | تقرير شهري | Settle Up | تصدير/استيراد | — | — | — |
| **Habits** | تظهر في Today | يوميات عادة | عادة مشتركة؟ | بيانات عادة | — | Stacking | بلوك عادة |
| **Roadmap** | خطوة يومية | ملاحظة بلوك | أعضاء | Mini-sheet | ميزانية خطة | عادة داعمة | — |

## 17. أفكار تصميم وتجربة — Design & UX

| الفكرة | الوصف وليه تفيد | المصدر | ربط | محركات | أولوية/جهد | حالة |
|---|---|---|---|---|---|---|
| **Adaptive Shell / هيكل متكيف** | موبايل: تبويبات سفلية؛ تابلت/قابل للطي: Rail؛ شاشة واسعة: Rail + شريط جانبي — نفس التنقل | [من المستخدم — في طلب المعمارية] | Main Tab | UI & Layout | عالية/كبير | 🔨 مخطط NEW-ARCHITECTURE |
| **Main Tab Customization / تخصيص التبويبات** | اختيار وترتيب وتبويب بداية (Q1) | [من المستخدم] | Settings | UI, Settings | عالية/متوسط | ❓ Q1 |
| **Home Widgets / ودجت الشاشة الرئيسية** | Today، عادات بضغطة، التقاط سريع، On This Day (Q11) | [من تطبيق: TickTick/Streaks](https://www.doeveryday.app/compare) | Capture, Habits | UI | عالية/متوسط | ✅ جزئياً G13 (منبه/شيء واحد + غرفة) |
| **Quick Settings Tile / بلاطة إعدادات سريعة** | التقاط سريع أو بدء تركيز من ستارة الإشعارات | [مني] | Capture, Pomodoro | UI | متوسطة/صغير | 💡 |
| **Swipe Actions Everywhere / سحب موحد** | سحب يمين/شمال بإجراءات قابلة للتخصيص في كل القوائم، مع تراجع | [من تطبيق: Things/TickTick] | كل القوائم | UI, Settings | متوسطة/متوسط | 💡 |
| **Empty States with Soul / حالات فارغة حية** | شاشة فاضية تعلمك الميزة بمثال وتقترح أول خطوة، مش فراغ وخلاص | [من تطبيق: Things/Day One] | كل الأقسام | UI | متوسطة/صغير | 💡 |
| **Onboarding by Doing / تعليم بالممارسة** | أول تشغيل: اعمل مهمة، عادة، ملاحظة — 3 خطوات حقيقية بدل شرح نظري | [مني] | — | UI | متوسطة/متوسط | 💡 |
| **Haptics & Micro-animations / لمسات حركية** | اهتزاز خفيف عند إتمام، حركة احتفال صغيرة عند إغلاق اليوم — قابلة للإيقاف | [من تطبيق: Things] | Tasks, Habits | UI, Settings | منخفضة/صغير | 💡 |
| **One-Hand Mode / وضع يد واحدة** | عناصر التحكم الأساسية تنزل لتحت، وبحث/إضافة في متناول الإبهام | [مني] | — | UI | متوسطة/متوسط | 💡 |
| **Large Text & Accessibility / إمكانية وصول** | أحجام خط أكبر، تباين معزز، أهداف لمس أكبر، دعم TalkBack كامل | [مني] | Settings | UI, Settings | عالية/متوسط | 💡 |
| **Seasonal / Ramadan Mode / وضع رمضان** | مواقيت صلاة/إفطار/سحور محلية، عادات ومهام تتظبط حوالين الشهر، هجري بارز — بدون شبكة بحساب فلكي محلي | [مني] | Today, Habits, People | Automation, UI | متوسطة/متوسط | 💡 |
| **Pet Companion Evolution / تطور الحيوان المرافق** | الحيوان الحالي يكبر/يتفاعل مع إنجاز اليوم والعادات | [مني] | Habits, Achievements | UI | منخفضة/صغير | 💡 |

> **Main والتصميم العام بالتفصيل:** [MAIN-AND-DESIGN-IDEAS.md](MAIN-AND-DESIGN-IDEAS.md)
> — 102 فكرة لMain بأنواعها الثلاثة (Room/Orbit/Dashboard) ونظام التصميم
> العام وClock وربط Main بالأقسام، بنفس تنسيق الملف ده ومن غير تكرار
> لأفكار الفصل ده.

## 18. أفكار المستخدم — Owner Ideas (مكان محجوز)

> هنا هتتضاف أفكار صاحب التطبيق لما يبعت باقي أفكاره، بنفس التنسيق،
> وسمها [من المستخدم]. ما تمسحش القسم ده.

| الفكرة | الوصف | القسم | أولوية/جهد | حالة |
|---|---|---|---|---|
| _(في الانتظار)_ | باقي أفكار المعمارية والميزات — الرسالة اتقطعت عند "How conditional setting" | عام | — | ❓ |

---

## 19. فهرس "لا ننسى" — Quick Index

قائمة مسطحة بكل فكرة جديدة في الملف ده، للمسح السريع. التفاصيل فوق.
142 بند = 144 صف في الجداول ناقص 🚫 Code Blocks و❓ Vault over
Bluetooth (قرار Q9) — دول مش في الفهرس. اللي اتضح إنه موجود متعلم ✅.

- [ ] [Tasks] Time Blocking — تخطيط اليوم بالساعات
- [ ] [Tasks] Morning Planning Ritual — طقس تخطيط الصبح
- [ ] [Tasks] Deadline vs Do Date — فرق التنفيذ والتسليم
- [ ] [Tasks] Eisenhower Matrix — مصفوفة الأولويات
- [ ] [Tasks] Saved Filters — فلاتر محفوظة
- [ ] [Tasks] Task Templates — قوالب مهام
- [ ] [Tasks] ❓ Energy Tag — وسم طاقة (مستبعدة حالياً)
- [ ] [Tasks] Waiting For — في انتظار رد
- [ ] [Tasks] ❓ Location Reminder — تذكير بالمكان
- [ ] [Tasks] ❓ Auto-Schedule — جدولة تلقائية كاملة
- [ ] [Habits] Habit Strength Score — درجة قوة العادة
- [ ] [Habits] Skip / Vacation Mode — تخطي وإجازة
- [ ] [Habits] 2-Day Rule — قاعدة اليومين
- [ ] [Habits] Measurable Habits — عادات قابلة للقياس
- [ ] [Habits] Habit Stacking — ربط عادة بعادة
- [ ] [Habits] Negative Habits — عادات للإقلاع
- [ ] [Habits] Heatmap Calendar — خريطة حرارية
- [ ] [Habits] ❓ Gamification خفيفة
- [ ] [Ideas] Idea Incubation — حضانة الأفكار
- [ ] [Ideas] Idea Scoring — تقييم سريع
- [ ] [Ideas] Random Idea — فكرة عشوائية
- [ ] [Ideas] Goal Progress from Data — تقدم الهدف من البيانات
- [ ] [Ideas] Idea → Project Wizard — معالج التحويل
- [ ] [Ideas] Stale Ideas Review — مراجعة الراكد
- [ ] [Notes] Backlinks Panel — لوحة الروابط الراجعة
- [ ] [Notes] Graph View — خريطة العلاقات
- [ ] [Notes] Daily Note — ملاحظة اليوم
- [ ] [Notes] Smart Folders — مجلدات ذكية
- [ ] [Notes] Nested Tags — وسوم متداخلة
- [ ] [Notes] ✅ جزئياً Note Templates Gallery — معرض قوالب
- [ ] [Notes] ❓ OCR Search — بحث داخل الصور
- [ ] [Notes] ❓ Handwriting — كتابة ورسم حر
- [ ] [Notes] ❓ Locked Note — ملاحظة مقفولة
- [ ] [Notes] Word Count & Goals — عدّاد كلمات وهدف
- [ ] [Notes] Embed Sheet View — تضمين عرض Sheet
- [ ] [Sheets] Rollup & Lookup — تجميع من جدول تاني
- [ ] [Sheets] Form View — نموذج إدخال
- [ ] [Sheets] Calendar & Gantt Views — تقويم وجانت
- [ ] [Sheets] Dashboard Blocks — لوحة مؤشرات
- [ ] [Sheets] Row Reminders — تذكير من صف
- [ ] [Sheets] ❓ Barcode/QR Cell — خلية باركود
- [ ] [Sheets] Pivot Summary — ملخص محوري
- [ ] [Sheets] ❓ Sheet Automations — قواعد تلقائية
- [ ] [Projects] Project Health — صحة المشروع
- [ ] [Projects] Milestones Timeline — خط معالم
- [ ] [Projects] Project Templates — قوالب مشاريع
- [ ] [Projects] Time Budget — ميزانية وقت
- [ ] [Projects] Project Journal — يوميات المشروع
- [ ] [Projects] Kanban across Projects — لوحة كل المشاريع
- [ ] [People] Keep-in-Touch Cadence — إيقاع التواصل
- [ ] [People] Interaction Log — سجل تفاعلات
- [ ] [People] Important Dates — تواريخ مهمة
- [ ] [People] Gift Ideas — أفكار هدايا
- [ ] [People] How We Met + Details — تفاصيل شخصية
- [ ] [People] Relationship Map — خريطة علاقات
- [ ] [People] Life Events — أحداث حياة
- [ ] [People] Pet Care Log — سجل رعاية الحيوان
- [ ] [People] ❓ Contacts Import — استيراد جهات الاتصال
- [ ] [Roadmap] Critical Path — المسار الحرج
- [ ] [Roadmap] Roadmap Templates — قوالب خرائط
- [ ] [Roadmap] Daily Next Step — خطوة النهاردة
- [ ] [Roadmap] Progress Snapshot — لقطة تقدم
- [ ] [Roadmap] Block → Flashcards — من بلوك لبطاقات
- [ ] [Connect] ❓ QR Pairing — اقتران بـQR
- [ ] [Connect] ✅ جزئياً Share Pack — حزمة مشاركة
- [ ] [Connect] Transfer History — سجل النقل
- [ ] [Connect] ❓ Wi-Fi Direct — نقل أسرع
- [ ] [Memorization] FSRS Scheduler — جدولة ذكية
- [ ] [Memorization] Cloze Cards — بطاقات إكمال
- [ ] [Memorization] Image Occlusion — إخفاء في صورة
- [ ] [Memorization] Review Forecast — توقع المراجعات
- [ ] [Memorization] Cards from Notes — بطاقات من ملاحظة
- [ ] [Memorization] Deck Import/Export — استيراد مجموعات
- [ ] [Memorization] ❓ Audio Cards — بطاقات صوتية
- [ ] [Ranking] Pairwise Ranking — مقارنة ثنائية
- [ ] [Ranking] Weighted Criteria — معايير موزونة
- [ ] [Ranking] Ranking → Decision Note — توثيق القرار
- [ ] [Important] Expiry Watch — مراقبة انتهاء
- [ ] [Important] ✅ جزئياً Quick Actions — إجراءات سريعة
- [ ] [Debts] Simplify Debts — تبسيط الديون
- [ ] [Debts] Split Expense — تقسيم مصروف
- [ ] [Debts] Settle Up Record — تسجيل التسوية
- [ ] [Debts] Debt Reminder — تذكير لطيف
- [ ] [Debts] Multi-Currency — عملات متعددة
- [ ] [Life] Sleep Debt — دين النوم
- [ ] [Life] Wind-Down Reminder — تذكير التهدئة
- [ ] [Life] ❓ Smart Alarm — منبه ذكي
- [ ] [Life] Zero-Based Budget — ميزانية صفرية
- [ ] [Life] ❓ Recurring Expenses — مصاريف متكررة (مستبعدة حالياً)
- [ ] [Life] Receipt Photo — صورة إيصال
- [ ] [Life] Focus Garden — حديقة تركيز
- [ ] [Life] Estimated vs Actual — تقدير مقابل فعلي
- [ ] [Life] Distraction Log — سجل تشتت
- [ ] [Life] On This Day — في مثل هذا اليوم
- [ ] [Life] Journal Prompts — أسئلة يومية
- [ ] [Life] Weekly Review Wizard — مراجعة أسبوعية موجهة
- [ ] [Life] Correlation Insights — علاقات خفية
- [ ] [Life] Mood & Energy Log — مزاج وطاقة
- [ ] [Vault] Vault Health — صحة الخزنة
- [ ] [Vault] TOTP Authenticator — رموز تحقق
- [ ] [Vault] Item Types — أنواع عناصر
- [ ] [Vault] ❓ Emergency Sheet — ورقة طوارئ
- [ ] [Vault] ❓ Travel Mode — وضع السفر
- [ ] [Vault] ❓ Autofill Service — ملء تلقائي
- [ ] [Vault] ❓ Passkeys — مفاتيح مرور
- [ ] [Settings] ✅ Theme Gallery — معرض ثيمات جاهزة (موجودة)
- [ ] [Settings] Per-Section Accent — لون مميز لكل قسم
- [ ] [Settings] Font Choices — اختيارات خط
- [ ] [Settings] Settings Presets — أوضاع جاهزة
- [ ] [Settings] What's New — إيه الجديد
- [ ] [Search] Command Palette — لوحة أوامر عامة
- [ ] [Search] Recent & Pinned — أخير ومثبت
- [ ] [Search] Search Operators — عوامل بحث
- [ ] [Search] ❓ Voice Search — بحث صوتي
- [ ] [Automation] ❓ Rule Builder — منشئ قواعد
- [ ] [Automation] Digest Notification — ملخص مجمع
- [ ] [Automation] Quiet Hours — ساعات هدوء
- [ ] [Automation] Automation Run Log — سجل تشغيل
- [ ] [ربط] Universal Capture Inbox — صندوق التقاط واحد
- [ ] [ربط] Unified Timeline — خط زمني موحد
- [ ] [ربط] Person 360 — صفحة شخص شاملة
- [ ] [ربط] Smart Blocks — بلوكات حية في الملاحظات
- [ ] [ربط] Mention Everywhere — ذكر في كل مكان
- [ ] [ربط] Convert Anything — تحويل أي عنصر
- [ ] [ربط] Dashboard Home — لوحة رئيسية قابلة للتركيب
- [ ] [ربط] Weekly Life Report — تقرير أسبوعي
- [ ] [ربط] Goal Tree — شجرة أهداف
- [ ] [ربط] Contextual Suggestions — اقتراحات سياقية
- [ ] [ربط] Trash & Undo Everywhere — سلة وتراجع عام
- [ ] [ربط] Archive Everything — أرشفة عامة
- [ ] [تصميم] Adaptive Shell — هيكل متكيف 🔨
- [ ] [تصميم] ❓ Main Tab Customization — تخصيص التبويبات (Q1)
- [x] [تصميم] ✅ جزئياً Home Widgets — ودجت الشاشة الرئيسية (G13)
- [ ] [تصميم] Quick Settings Tile — بلاطة إعدادات سريعة
- [ ] [تصميم] Swipe Actions Everywhere — سحب موحد
- [ ] [تصميم] Empty States with Soul — حالات فارغة حية
- [ ] [تصميم] Onboarding by Doing — تعليم بالممارسة
- [ ] [تصميم] Haptics & Micro-animations — لمسات حركية
- [ ] [تصميم] One-Hand Mode — وضع يد واحدة
- [ ] [تصميم] Large Text & Accessibility — إمكانية وصول
- [ ] [تصميم] Ramadan Mode — وضع رمضان
- [ ] [تصميم] Pet Companion Evolution — تطور الحيوان المرافق

---

## مصادر الإلهام

أنماط وأفكار فقط، مش نسخ تصميمات:

- Notes: [مقارنة Notion/Obsidian/Bear](https://www.apppicked.com/en/blog/notion-vs-obsidian-vs-bear-note-taking-app-comparison)، [أفضل تطبيقات ملاحظات](https://www.best-app.io/articles/best-note-taking-apps)
- Tasks: [Todoist/TickTick/Things](https://panbloom.com/blog/task-management-showdown-todoist-vs-ticktick-vs-things-3/)، [Sunsama/Motion](https://aitoolswiki.com/blogs/motion-vs-sunsama)
- Habits: [ماذا يحدث عند فوات يوم](https://effortkeeper.com/insights/what-habit-apps-do-when-you-miss-a-day)، [مقارنة تطبيقات عادات](https://www.doeveryday.app/compare)
- Sheets: [Airtable](https://toolstack.io/tools/airtable)
- People: [Monica](https://fossshelf.com/tools/monica)، [Monica vs Mesh](https://www.monicahq.com/en/compare/monica-vs-mesh/)
- Memorization: [Anki FSRS](https://www.nextlang.co/how-to/anki-fsrs-explained)، [إحصاءات Anki](https://docs.ankiweb.net/manual/stats)
- Debts/Money: [Splitwise](https://play.google.com/store/apps/details?id=com.Splitwise.SplitwiseMobile&gl=DE)، [YNAB](https://confidentbudget.com/compare/splitwise-and-ynab/)
- Vault: [Bitwarden vs 1Password](https://forgepc.co.uk/versus/bitwarden-vs-1password)
- Life: [Day One](https://productivity-apps.com/apps/day-one-journal)، [Sleep as Android](https://productivity-apps.com/apps/sleep-as-android)، [Forest/Focus To-Do](https://productivity-apps.com/apps/compare/focus-to-do-vs-forest)
