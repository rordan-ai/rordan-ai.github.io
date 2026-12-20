# Joyride Orange · Joy לאנדרואיד

**״פתח את וייז״. זה כל מה שצריך להגיד.**

עם ג׳וי, פקודה קולית אחת יכולה לחסוך לכם סדרה של לחיצות. אמרו ״גלול למטה״ או ״הקרא לי את ההודעה שעל המסך״ וגלו כמה מהר אפשר לעבור מדיבור לביצוע, בלי לחפש את הכפתור הבא.

ג׳וי משתמשת ביכולות Skydive של ChatGPT כדי להבין מה מופיע על המסך ולפעול עבורכם באפליקציות שבחרתם להשאיר פתוחות לגישה.

## 📥 [הורדה ישירה של Joyride Orange 0.6.10 לאנדרואיד (APK)](https://github.com/rordan-ai/rordan-ai.github.io/releases/download/joyride-v0.6.10/Joyride-Orange-0.6.10-release.apk?download=1)

Android 14+ · ARM64 · 153.5 MB · [SHA-256](https://github.com/rordan-ai/rordan-ai.github.io/releases/download/joyride-v0.6.10/SHA256SUMS.txt)

בגרסה זו בחרו בתפריט ⋮ ← משוב קולי ← קול עברי מובנה. לחצו על הדוגמה, שמרו והתחילו שיחה חדשה.

**[סרטון בעברית עם קריינות וכתוביות](Joyride-Guide-HE.mp4?raw=true) · [מדריך בעברית](Joyride-Guide-HE.md) · [English video](Joyride-Guide-EN.mp4?raw=true) · [English guide](Joyride-Guide-EN.md)**

[כתוביות בעברית](Joyride-Guide-HE.srt) · [English captions](Joyride-Guide-EN.srt)

**“Open Waze.” Just say the word.**

With Joy, one voice command can save you a string of taps. Say “Scroll down” or “Read the message on screen” and see how quickly you can get things done without hunting for the next button.

Joy uses ChatGPT’s Skydive capabilities to understand what’s on screen and act for you in the apps you leave accessible.

השימוש ב־Skydive דורש חשבון עם גישה לשירות. זמינות הפעולות ומהירות הביצוע משתנות לפי האפליקציה, המנוע והחיבור לרשת.

Skydive requires an eligible account. Available actions and speed vary by app, AI provider and connection.

גרסת בדיקה חתומה. אפשר לעדכן מעל 0.6.9 החתומה. בהתקנה ראשונה או במעבר מגרסת Debug הגדירו חסימות לפני השיחה הראשונה. השאירו את Play Protect פעיל ועצרו אם ההתקנה נחסמת. החתימה אינה אישור בטיחות. 88 בדיקות יחידה עברו בגרסת Debug. קובץ ההפצה לא נבדק על מכשיר פיזי.

Signed prerelease. Updates signed 0.6.9 in place. If installing fresh or moving from Debug, configure blocked apps before starting. Keep Play Protect enabled and stop if blocked. The signature does not certify safety. 88 Debug unit tests passed. The release APK has not been tested on physical hardware.

**[קוד המקור של 0.6.10 · Source code](https://github.com/rordan-ai/rordan-ai.github.io/tree/joyride-guide/source) · [הורדת הענף המלא · Download ZIP](https://github.com/rordan-ai/rordan-ai.github.io/archive/refs/heads/joyride-guide.zip)**

הקוד מפורסם לניסוי. [הוראות הבנייה](source/README-HE.md) מתייחסות לקובצי השינויים ולגרסת הבסיס הקבועה. אין מפתחות חתימה במאגר. המודל הקולי בעברית מיועד לשימוש לא מסחרי.

## מה אפשר לעשות עם Joy?

Joy מאפשרת לדבר עם עוזר בזמן שהוא רואה את חלון האפליקציה הפעילה ויכול לפעול בו. אפשר לנסות ״פתח את המחשבון״, ״חשב שבע כפול שמונה״ או ״הקרא את הטקסט שמופיע במסך״. ההצלחה תלויה במנוע, בשפה ובמה שנגיש בחלון. זו גרסת ניסוי עצמאית המבוססת על [Joyride](https://github.com/fundotinc/joyride). הקובץ מיועד לבדיקה לא מסחרית.

**חשוב לפני התחלת שיחה** — אפליקציות שלא חסמתם זמינות כברירת מחדל. חסמו קודם יישומים רגישים. תמונות חלון ושמע או תמליל עשויים להגיע לספק שבחרתם, ופעולות עשויות להתבצע ללא אישור נוסף. מידע שמופיע בתוך חלון מותר עשוי להיחשף גם אם מקורו באפליקציה חסומה.

### מה קיים בקוד של גרסת הניסוי 0.6.6

- הממשק המקורי וחיבור ChatGPT דרך Skydive לחשבונות מתאימים. אפשר להפעיל שיחה מהאפליקציה ולהוסיף קיצור דרך או אריח הגדרות מהירות.
- שיחה רציפה ב־Gemini Live עם בחירת קול, אפשרות להשתקה ותמלול כשהספק מחזיר טקסט. השתקה משאירה את השיתוף פעיל.
- Gemini רגיל, Claude, OpenRouter ו־Ollama מקומי עם מודל ראייה תואם. במצבים אלה Android מתמלל עברית ועד חמישה צעדים מתבצעים לכל פקודה. גם עם שרת מקומי התמלול עשוי להשתמש ברשת.
- כניסה נפרדת לכל ספק, שמירת מפתחות מוצפנת במכשיר ואפשרות למחיקתם. שימוש בשירותים עשוי לעלות כסף. אין מעבר אוטומטי לספק אחר במקרה של תקלה.
- פתיחת אפליקציה, לחיצה, גלילה, גרירה, הקלדה וחזרה בהתאם למנוע. הקראת טקסט מקומית בעברית או בקול של Android ומשוב קולי לפי הגדרות הספק. אין הבטחה להקראת כל הודעה או לביצוע כל פקודה.
- רשימת חסימות עם חיפוש, סמלים ושמירה. בדיקת החלון לפני שיתוף ופעולה, הגבלת חלונות מערכת ושדות סיסמה מזוהים. החסימה חלה על גישת העוזר ואינה מונעת פתיחה של יישום בטלפון.
- חיווי נגישות וקישור להגדרות, ניסיון לסגור את וילון ההתראות אם נפתח בגרירה של Joy, ועצירת שיחה דרך הכפתור האדום, התראה או נעילת המסך. שיחה מוגבלת לעשר דקות.
- השכמה ניסיונית במילים Hey Joy או בשם מתוך 11 אפשרויות. ניתן לבחור את Joy כעוזר מערכת. ההמתנה המקומית מוגבלת לשעה, עם התראה ומוני שמע לבדיקת מסך כבוי. נדרשים פתיחת נעילה ואישור שיתוף. אין האזנה בטלפון כבוי לחלוטין.

**בגרסת 0.6.10** סרטון ההדרכה בעברית כולל קריינות וכתוביות. אפשר לצפות בו ישירות באפליקציה ולדלג לכל אחד מששת הפרקים. התמיכה בספקים ובהשכמה דורשת בדיקה בכל מכשיר וחשבון.

## What can Joy do?

Joy is an experimental Android voice assistant based on [Joyride](https://github.com/fundotinc/joyride). It can see the active app window and act on spoken requests. Try “Open the calculator”, “Calculate seven times eight” or “Read the text on this screen”. Results depend on the provider, language and accessible content. This independent project is unaffiliated with OpenAI. This branch includes the 0.6.10 source overlay and guides. Use the signed prerelease link above.

**Before sharing**, block sensitive apps. Unchecked and newly installed apps are generally accessible. Your provider may receive audio or transcripts and window images. Actions may run without another confirmation. Private content in an allowed window can still be visible.

### Features in the 0.6.10 test code

- Original Joyride interface and ChatGPT via Skydive for eligible accounts, with home screen and Quick Settings options.
- Continuous Gemini Live audio, voice selection, mute and captions when the provider returns a transcript. Muting replies leaves sharing active.
- Standard Gemini, Claude, OpenRouter and local Ollama with a compatible vision model. These modes use Android Hebrew recognition and up to five steps per request. Speech recognition may use the network even with Ollama.
- Provider-specific credentials, encrypted device storage and key removal. Providers may charge for use. There is no automatic provider fallback.
- Launch, tap, scroll, drag, type and go back where supported. Local Hebrew or Android text readout and provider-dependent voice feedback. Individual messages and actions may be unavailable.
- Searchable blocklist with icons and saved choices. Window checks restrict system screens and detected password fields. Blocking limits Joy’s access and does not prevent an app from opening.
- Accessibility status and settings shortcut. Joy tries once to close the notification shade after an unintended pull. Stop with the red button, notification or screen lock. Sessions last up to ten minutes.
- Experimental local wake detection with Hey Joy or one of eleven names, optional Android assistant role, visible notification and screen-off audio counters. Standby lasts up to an hour. Unlock and confirm sharing after detection. A powered-off phone cannot listen.

**0.6.10** includes a narrated Hebrew walkthrough with captions and six selectable chapters in the local player. Hardware and provider compatibility still need testing.

### Build 0.6.10

Download this branch and enter [source](https://github.com/rordan-ai/rordan-ai.github.io/tree/joyride-guide/source). The [build script](source/BUILD.sh) checks out [Joyride at 27703b0](https://github.com/fundotinc/joyride/tree/27703b048144f9b1b42c33e188bd7b03239a4fcb) and overlays the modified app and kernel. Use Linux, Git, curl, JDK 21, Android SDK 37.0 with Build Tools 36.0.0 and 37.0.0 and Python 3.11 with venv. Set JAVA_HOME and ANDROID_HOME, then run `bash BUILD.sh`. This downloads dependencies and voice models, runs unit tests and builds a debug APK. A release build was signed separately. No signing keys are included.

### קרדיטים · Credits

**תודה מיוחדת ל־Thomas Dimson ולכל מי שתרמו לפיתוח [Joyride המקורי ב־GitHub](https://github.com/fundotinc/joyride)**, שעליו מבוססת גרסת Orange.

**Special thanks to Thomas Dimson and the contributors to [fundotinc/joyride](https://github.com/fundotinc/joyride)**, the original project behind Joyride Orange.

[Original Joyride project · הפרויקט המקורי](https://github.com/fundotinc/joyride) · Copyright © 2026 Thomas Dimson and contributors · [MIT License](source/LICENSE-upstream.txt)

Samsung recordings edited for privacy. Hebrew narration and captions provided by the project owner. English narration uses CMU Flite SLT.

[Upstream MIT license](source/LICENSE-upstream.txt) · [Dependency notices](source/app/src/main/assets/licenses/NOTICE.txt) · [Hebrew voice license](source/app/src/main/assets/voice/NOTICE.txt)
