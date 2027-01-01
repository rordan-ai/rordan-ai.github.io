# קוד המקור של Joyride Orange 0.6.15

[הורדת ה־APK החתום](https://github.com/rordan-ai/rordan-ai.github.io/releases/download/joyride-v0.6.15/Joyride-Orange-0.6.15-release.apk?download=1) · [תכונות והתקנה](../README.md) · [מדריך עברי](../Joyride-Guide-HE.md) · [English](../Joyride-Guide-EN.md)

גרסת Android למכשירי ARM64 עם Android 14 ומעלה. חבילת ההפצה היא `inc.fun.joyride.guarded.orange`, עם `versionCode 51`. חבילת Debug משתמשת בסיומת `.test615` ובהגדרות נפרדות.

## מבנה הפרויקט

תיקיות `app` ו־`kernel` מכילות את הקבצים שמתווספים לקוד של [Joyride המקורי בגרסה הקבועה לבנייה](https://github.com/fundotinc/joyride/tree/27703b048144f9b1b42c33e188bd7b03239a4fcb) או מחליפים קבצים בו. תסריטי הבנייה מורידים אותו לתיקייה זמנית, מעתיקים את הקבצים, מכינים את מודל הקול העברי ואת מודל ההשכמה ומפעילים את Gradle.

| תחום | קבצים מרכזיים |
|---|---|
| מסכי הפעלה, משוב ובחירת יישומים | [MainActivity](app/src/main/java/inc/fun/joyride/MainActivity.kt), [BlockPicker](app/src/main/java/inc/fun/joyride/BlockPicker.kt) |
| קלט קולי והקראה | [VoiceIntent](kernel/service/src/inc/fun/joyride/skydive/VoiceIntent.kt), [ReadPosition](kernel/service/src/inc/fun/joyride/skydive/ReadPosition.kt), [SkydiveForeground](kernel/service/src/inc/fun/joyride/skydive/SkydiveForeground.kt) |
| Azure Speech, תמלול והשמעה | [AzureSpeech](kernel/service/src/inc/fun/joyride/skydive/AzureSpeech.kt), [SkyAudio](kernel/service/src/inc/fun/joyride/skydive/SkyAudio.kt) |
| השכמה ועוזר | [HeyJoy](app/src/main/java/inc/fun/joyride/HeyJoy.kt), [JoyAssistant](app/src/main/java/inc/fun/joyride/JoyAssistant.kt) |
| מנועים חיצוניים | [ExternalSession](kernel/service/src/inc/fun/joyride/skydive/ExternalSession.kt), [Providers](kernel/service/src/inc/fun/joyride/skydive/Providers.kt) |

## בנייה ובדיקות

בסביבת Linux הכינו Bash, Git, curl, unzip, Java 21, Python 3.11 עם venv, Android SDK Platform 37.0 ו־Build Tools בגרסאות 36.0.0 ו־37.0.0. הגדירו `ANDROID_HOME` וחיבור להורדת התלויות. מתוך התיקייה `source` בחרו את הפקודה המתאימה.

| פקודה | תוצאה |
|---|---|
| `bash BUILD.sh` | בדיקות יחידה וחבילת Debug נפרדת |
| `bash BUILD-CANDIDATE.sh` | בדיקות יחידה, בניית Release ללא חתימה, בדיקת מזהה וגרסה, יישור ובדיקת הארכיון. להרצה ללא משתני חתימה |
| `bash BUILD-RELEASE.sh` | בנייה וחתימה עם מפתח משלכם ובדיקת טביעת האצבע הצפויה |

לבנייה עם חתימה מקומית, הגדירו בסביבה מאובטחת את `SKYDROID_STORE` כנתיב מוחלט למאגר המפתחות עם הכינוי `skydroid`, את `SKYDROID_PASSWORD` כסיסמה ואת `JOY_CERT_SHA256` כטביעת האצבע של תעודת החתימה ב־64 תווים הקסדצימליים. אין לכלול מפתחות או סיסמאות במאגר. חבילה חתומה במפתח אחר אינה מתאימה לעדכון מעל ההפצה המקורית.

[בדיקות היחידה ובניית ההפצה](https://github.com/rordan-ai/rordan-ai.github.io/actions/runs/53199192557) · [בדיקת החתימה וההורדה הציבורית](https://github.com/rordan-ai/rordan-ai.github.io/actions/runs/53199957068) · [בדיקות פקודות והקראה](app/src/test/java/inc/fun/joyride/skydive/VoiceIntentTest.kt)

הבדיקות האוטומטיות משתמשות גם בדוגמאות של מבני נגישות. להערכת דיבור, השכמה ברקע, חלונות של יישומים חיצוניים וקול הילה נדרשת בדיקה במכשיר עם ההרשאות והחשבון המתאימים.

## קרדיטים ורישיונות

הפרויקט מבוסס על [Joyride](https://github.com/fundotinc/joyride) מאת Thomas Dimson והתורמים. הקול העברי המובנה מוגבל לשימוש לא מסחרי.

[רישיון המקור](LICENSE-upstream.txt) · [רישיונות תלויות](app/src/main/assets/licenses/NOTICE.txt) · [רישיון הקול](app/src/main/assets/voice/NOTICE.txt)
