# Joyride Orange 0.6.15 לאנדרואיד

## [להורדה ישירה של Joyride Orange 0.6.15 ‏(APK)](https://github.com/rordan-ai/rordan-ai.github.io/releases/download/joyride-v0.6.15/Joyride-Orange-0.6.15-release.apk?download=1)

Android 14 ומעלה · ARM64 · 153.6 MB · [בדיקת SHA-256](https://github.com/rordan-ai/rordan-ai.github.io/releases/download/joyride-v0.6.15/SHA256SUMS.txt) · [English guide](Joyride-Guide-EN.md)

**״הקרא לי את ההודעה שלפני האחרונה״** — פתחו שיחה בוואטסאפ כך ששתי ההודעות נראות, הפעילו את Joy ואמרו את הפקודה. עם הקול המובנה, קול Android או הילה של Microsoft Azure, כשהבקשה מזוהה והטקסט נגיש, תשמעו את ההודעה ישירות.

Joy היא עוזרת קולית עצמאית לאנדרואיד. היא יכולה לפתוח יישומים, לחפש, לגלול, ללחוץ ולהקליד לפי בקשתכם בחלון שאתם משתפים. הפעולות הזמינות תלויות במנוע, בחיבור ובמה שהיישום מציג. לשימוש ב־ChatGPT עם Skydive נדרש חשבון עם גישה מתאימה. זהו פרויקט עצמאי לשימוש אישי ולא מסחרי, ללא שיוך רשמי ל־OpenAI.

[מדריך התקנה והפעלה בעברית](Joyride-Guide-HE.md) · [English setup and features](Joyride-Guide-EN.md) · [קוד המקור והוראות בנייה](source/README-HE.md) · [הורדת הפרויקט כ־ZIP](https://github.com/rordan-ai/rordan-ai.github.io/archive/refs/heads/joyride-guide.zip)

## מה אפשר לבקש מג׳וי

| מה אומרים | מה ג׳וי עושה |
|---|---|
| ״כנסי לוויז״ | יכולה לומר ״אני נכנסת לוייז״ ולפתוח את Waze |
| ״פתח וייז וקח אותי לרחוב הרצל בתל אביב״ | יכולה להשמיע את יעד הניווט ולבקש מסלול ב־Waze |
| ״גללי למטה״ | גוללת את החלון הפעיל |
| ״הקרא לי את ההודעה שלפני האחרונה״ | בוחרת את הודעת הטקסט הגלויה השנייה מהסוף בשיחה פתוחה |
| ״הקריאי לי את ההודעה האחרונה מדורית״ | בוחרת מבין ההודעות שבהן שם השולחת מזוהה |
| ״קראי לי את הכותרת הראשונה מלמעלה״ | מחפשת כותרת נגישה בראש התוכן הגלוי |

בצ׳אט פתוח סופרים מהתחתית כשמבקשים את ההודעה האחרונה. ברשימת שיחות גלויה ״האחרונה״ מציינת את התצוגה המקדימה העליונה. שיחות נעוצות יכולות להשפיע על הסדר. הבחירה תלויה בתמלול ובטקסט שהיישום מעמיד לרשות שירות הנגישות. אם חסר טקסט גלוי, גללו לפריט המבוקש וחזרו על הבקשה. טקסט שמופיע רק בתוך תמונה אינו זמין להקראה דרך הנגישות.

## מתחילים דרך ☰ הפעלה ראשונית

תשעה שלבים מקשרים לפרטי היישום, לנגישות, למיקרופון ולהתראות, לחיבור למנוע, לחסימת אפליקציות, לבחירת עוזר, למשוב הקולי, להפעלה מיידית ולהשכמה קולית. ההפעלה המיידית וההשכמה הן לבחירתכם.

- **משוב קולי** — בחרו קול עברי מובנה, קול Android או Microsoft Azure. אפשר גם להשתיק תשובות או לבחור שמע ישיר מ־Skydive כשזמין. בפקודות נתמכות ג׳וי יכולה לומר למשל ״אני נכנסת לוייז״. החיווי מתאר את הבקשה שזוהתה. הקראה מתחילה רק כשמבקשים אותה. שמע ישיר ו־Gemini Live תלויים בתשובת השירות ואינם מפעילים את מנגנון ההקראה המקומי.
- **הילה בעברית** — במסלול ChatGPT, בתפריט המשוב בחרו Microsoft Azure, הזינו קוד אזור ומפתח של Azure Speech ובדקו את הקול. אפשר להשתמש בקול המובנה ללא מפתח של Microsoft. [הוראות החיבור](Joyride-Guide-HE.md#azure)
- **כפתור הצד ו־Hey Joy** — הגדירו את Joy כעוזרת, ובמכשיר תומך שייכו את הלחיצה לעוזר הדיגיטלי. ההמתנה המקומית למילת ההשכמה נמשכת עד שעה ויכולה להתחדש אחרי שיחה עד תום השעה המקורית.
- **כניסה מיידית** — בהפעלת האפשרות במסלול ChatGPT, אחרי בחירת Joy כעוזרת ברירת מחדל, אישור התראות ובדיקת החסימות, לחיצה או זיהוי סופי של מילת ההשכמה במכשיר פתוח יכולים להתחיל שיתוף ושליטה ללא מסך אישור נוסף. גם קול של אדם אחר עשוי להפעיל את השיתוף.
- **בחירת מנוע** — מלבד ChatGPT קיימות אפשרויות לחיבור Gemini Live, Gemini, Claude, OpenRouter ו־Ollama. התמיכה בקול, בתמלול ובהקראה משתנה בין המנועים.

**Joyride Orange for Android** supports voice commands, targeted Hebrew reading of accessible on-screen text, spoken feedback, an optional Microsoft Azure Hebrew voice, app blocking, side-button activation and local Hey Joy standby. [Setup, examples and privacy in English](Joyride-Guide-EN.md).

## שליטה ופרטיות

לפני השיחה הראשונה סמנו ב״אפליקציות חסומות״ יישומים שאין לשתף. ברירת המחדל מאפשרת גישה ליישומים רגילים שלא חסמתם, כולל חדשים. תוכן רגיש עלול להופיע גם בחלון מותר. בהתאם למנוע, תמונות של החלון הפעיל, שמע או תמליל נשלחים לשירות שבחרתם. בחירת Azure מוסיפה העברת קטעי דיבור וטקסט ל־Microsoft וייתכן חיוב.

הכפתור הצף משתיק את המיקרופון בלבד. לסיום שיתוף לחצו על Stop או על התראת השיחה. נעילת המסך מסיימת שיחה פעילה. להמתנה ברקע יש התראת עצירה נפרדת.

[סרטון היכרות בעברית](Joyride-Guide-HE.mp4?raw=true) · [כתוביות](Joyride-Guide-HE.srt) · [English video](Joyride-Guide-EN.mp4?raw=true) · [Captions](Joyride-Guide-EN.srt). מיקום הפקדים בסרטונים עשוי להיות שונה. להנחיות עדכניות השתמשו ב״הפעלה ראשונית״.

[גרסה חתומה ב־GitHub](https://github.com/rordan-ai/rordan-ai.github.io/releases/tag/joyride-v0.6.15) · [בדיקות ובנייה](https://github.com/rordan-ai/rordan-ai.github.io/actions/runs/53199192557)

## קרדיטים ורישיונות · Credits

תודה ל־Thomas Dimson ולתורמים ל־[Joyride המקורי](https://github.com/fundotinc/joyride). גרסת Orange מבוססת על עבודתם.

Original Joyride © 2026 Thomas Dimson and contributors · [MIT](source/LICENSE-upstream.txt) · [Dependency notices](source/app/src/main/assets/licenses/NOTICE.txt) · [Hebrew voice license](source/app/src/main/assets/voice/NOTICE.txt)

סרטוני Samsung נערכו לשמירה על פרטיות. הקריינות והכתוביות בעברית נמסרו בידי בעל הפרויקט. הקריינות באנגלית הופקה באמצעות CMU Flite SLT.
