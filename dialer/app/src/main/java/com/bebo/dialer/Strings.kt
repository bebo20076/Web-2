package com.bebo.dialer

import androidx.compose.runtime.Composable

val Languages = listOf("English", "العربية", "Français")

private val en = mapOf(
    "is_calling" to "is calling you", "glass_call" to "Glass style on call screen", "access" to "Accessibility", "access_hint" to "Helps if you can’t hear or see well.", "announce" to "Announce caller name out loud", "speak_keys" to "Speak digits as I dial", "large_text" to "Larger text", "flash" to "Blink camera flash on calls", "screen_flash" to "Flash the screen on calls", "vibe" to "Strong vibration on calls", "test_voice" to "Test the voice",
    "style" to "Style", "glass" to "Glass style", "key_fx" to "Key press effect", "fx_none" to "None", "fx_bounce" to "Bounce", "fx_glow" to "Glow", "fx_wave" to "Wave", "fx_all" to "All",
    "favorites" to "Favorites", "recents" to "Recents", "contacts" to "Contacts", "keypad" to "Keypad",
    "customize" to "Customize", "make_default" to "Make this your default Phone app to get the custom call screen.",
    "set_default" to "Set as default", "no_fav" to "No favorites — star contacts in your contacts app",
    "no_recent" to "No recent calls", "no_contacts" to "No contacts", "search" to "Search", "all" to "All",
    "missed" to "Missed", "unknown" to "Unknown", "phone" to "phone", "incoming" to "incoming call…",
    "calling" to "calling…", "on_hold" to "on hold", "ended" to "Call ended", "decline" to "Decline",
    "accept" to "Accept", "mute" to "mute", "speaker" to "speaker", "hold" to "hold", "hide" to "Hide",
    "slide" to "slide to answer", "accent" to "Accent color", "appearance" to "Appearance",
    "system" to "System", "light" to "Light", "dark" to "Dark", "language" to "Language",
    "call_bg" to "Call screen colors", "keypad_sec" to "Keypad", "outlined" to "Outlined keys",
    "letters" to "Show letters (ABC)", "haptics" to "Haptic feedback", "default_app" to "Default phone app",
    "is_default" to "✓ This is your default Phone app", "wall_app" to "App wallpaper",
    "wall_call" to "Call screen wallpaper", "video_call" to "Incoming call video",
    "choose_image" to "Choose photo", "choose_video" to "Choose video", "remove" to "Remove",
    "dim" to "Darkness", "blur" to "Blur", "incoming_style" to "Incoming call style",
    "st_buttons" to "Buttons", "st_slide" to "Slide", "st_pulse" to "Pulse",
    "preview" to "Preview incoming call", "allow_phone" to "Allow the Phone permission first",
    "video_sound" to "Play video sound", "saved" to "Saved",
)

private val ar = mapOf(
    "is_calling" to "يتصل بك", "glass_call" to "ستايل زجاجي في شاشة المكالمة", "access" to "إمكانية الوصول", "access_hint" to "تساعدك لو عندك صعوبة في السمع أو النظر.", "announce" to "نطق اسم المتصل بصوت عالٍ", "speak_keys" to "نطق الأرقام أثناء الطلب", "large_text" to "تكبير الخط", "flash" to "وميض فلاش الكاميرا عند الاتصال", "screen_flash" to "وميض الشاشة عند الاتصال", "vibe" to "اهتزاز قوي عند الاتصال", "test_voice" to "تجربة الصوت",
    "style" to "الستايل", "glass" to "ستايل زجاجي", "key_fx" to "تأثير الضغط", "fx_none" to "بدون", "fx_bounce" to "ارتداد", "fx_glow" to "توهج", "fx_wave" to "موجة", "fx_all" to "الكل",
    "favorites" to "المفضلة", "recents" to "الأخيرة", "contacts" to "جهات الاتصال", "keypad" to "لوحة الأرقام",
    "customize" to "تخصيص", "make_default" to "اجعل هذا التطبيق تطبيق الهاتف الافتراضي لتفعيل شاشة المكالمة المخصصة.",
    "set_default" to "تعيين كافتراضي", "no_fav" to "لا توجد مفضلة — ضع نجمة على جهات الاتصال",
    "no_recent" to "لا توجد مكالمات حديثة", "no_contacts" to "لا توجد جهات اتصال", "search" to "بحث", "all" to "الكل",
    "missed" to "الفائتة", "unknown" to "غير معروف", "phone" to "هاتف", "incoming" to "مكالمة واردة…",
    "calling" to "جارٍ الاتصال…", "on_hold" to "في الانتظار", "ended" to "انتهت المكالمة", "decline" to "رفض",
    "accept" to "رد", "mute" to "كتم", "speaker" to "مكبر الصوت", "hold" to "انتظار", "hide" to "إخفاء",
    "slide" to "اسحب للرد", "accent" to "اللون الأساسي", "appearance" to "المظهر",
    "system" to "النظام", "light" to "فاتح", "dark" to "داكن", "language" to "اللغة",
    "call_bg" to "ألوان شاشة المكالمة", "keypad_sec" to "لوحة الأرقام", "outlined" to "أزرار مفرغة",
    "letters" to "إظهار الحروف (ABC)", "haptics" to "الاهتزاز عند اللمس", "default_app" to "تطبيق الهاتف الافتراضي",
    "is_default" to "✓ هذا هو تطبيق الهاتف الافتراضي", "wall_app" to "خلفية التطبيق",
    "wall_call" to "خلفية شاشة المكالمة", "video_call" to "فيديو المكالمة الواردة",
    "choose_image" to "اختر صورة", "choose_video" to "اختر فيديو", "remove" to "إزالة",
    "dim" to "التعتيم", "blur" to "الضبابية", "incoming_style" to "شكل المكالمة الواردة",
    "st_buttons" to "أزرار", "st_slide" to "سحب", "st_pulse" to "نبض",
    "preview" to "معاينة المكالمة الواردة", "allow_phone" to "اسمح بإذن الهاتف أولاً",
    "video_sound" to "تشغيل صوت الفيديو", "saved" to "تم الحفظ",
)

private val fr = mapOf(
    "is_calling" to "vous appelle", "glass_call" to "Style verre sur l’écran d’appel", "access" to "Accessibilité", "access_hint" to "Aide si vous entendez ou voyez mal.", "announce" to "Annoncer le nom de l’appelant", "speak_keys" to "Prononcer les chiffres composés", "large_text" to "Texte plus grand", "flash" to "Flash de l’appareil photo lors des appels", "screen_flash" to "Clignotement de l’écran lors des appels", "vibe" to "Vibration forte lors des appels", "test_voice" to "Tester la voix",
    "style" to "Style", "glass" to "Style verre", "key_fx" to "Effet de touche", "fx_none" to "Aucun", "fx_bounce" to "Rebond", "fx_glow" to "Lueur", "fx_wave" to "Onde", "fx_all" to "Tout",
    "favorites" to "Favoris", "recents" to "Récents", "contacts" to "Contacts", "keypad" to "Clavier",
    "customize" to "Personnaliser", "make_default" to "Définissez cette app comme Téléphone par défaut pour l'écran d'appel personnalisé.",
    "set_default" to "Définir par défaut", "no_fav" to "Aucun favori — ajoutez une étoile à vos contacts",
    "no_recent" to "Aucun appel récent", "no_contacts" to "Aucun contact", "search" to "Rechercher", "all" to "Tous",
    "missed" to "Manqués", "unknown" to "Inconnu", "phone" to "téléphone", "incoming" to "appel entrant…",
    "calling" to "appel en cours…", "on_hold" to "en attente", "ended" to "Appel terminé", "decline" to "Refuser",
    "accept" to "Accepter", "mute" to "muet", "speaker" to "haut-parleur", "hold" to "attente", "hide" to "Masquer",
    "slide" to "faire glisser pour répondre", "accent" to "Couleur d'accent", "appearance" to "Apparence",
    "system" to "Système", "light" to "Clair", "dark" to "Sombre", "language" to "Langue",
    "call_bg" to "Couleurs de l'écran d'appel", "keypad_sec" to "Clavier", "outlined" to "Touches contour",
    "letters" to "Afficher les lettres (ABC)", "haptics" to "Retour haptique", "default_app" to "App Téléphone par défaut",
    "is_default" to "✓ C'est votre app Téléphone par défaut", "wall_app" to "Fond d'écran de l'app",
    "wall_call" to "Fond de l'écran d'appel", "video_call" to "Vidéo d'appel entrant",
    "choose_image" to "Choisir une photo", "choose_video" to "Choisir une vidéo", "remove" to "Retirer",
    "dim" to "Assombrir", "blur" to "Flou", "incoming_style" to "Style d'appel entrant",
    "st_buttons" to "Boutons", "st_slide" to "Glisser", "st_pulse" to "Pulsation",
    "preview" to "Aperçu d'appel entrant", "allow_phone" to "Autorisez d'abord l'accès Téléphone",
    "video_sound" to "Son de la vidéo", "saved" to "Enregistré",
)

private val tables = listOf(en, ar, fr)

fun trNow(key: String): String = tables[Prefs.lang][key] ?: en[key] ?: key

@Composable
fun tr(key: String): String = trNow(key)
