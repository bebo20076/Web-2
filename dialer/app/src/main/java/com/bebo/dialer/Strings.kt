package com.bebo.dialer

import androidx.compose.runtime.Composable

val Languages = listOf("English", "العربية", "Français")

private val en = mapOf(
    "choose_sim" to "Choose SIM", "no_sim" to "No SIM found — allow the Phone permission", "sim_sec" to "SIM for calls", "sim_ask" to "Ask every time",
    "edge" to "Edge lighting (incoming calls)", "off" to "Off", "edge_rainbow" to "Rainbow", "edge_pulse" to "Pulse", "edge_comet" to "Comet", "edge_neon" to "Neon", "edge_color" to "Color", "edge_width" to "Thickness", "edge_radius" to "Corner roundness", "edge_speed" to "Speed", "edge_hint" to "Tip: use “Preview incoming call” and move Corner roundness until the light hugs your screen’s corners.",
    "speed_dial" to "Speed dial", "sd_search" to "Search name or type a number", "sd_use_number" to "Use number", "sd_hint" to "Long-press 1–5 on the keypad to call instantly. Tap a slot to choose who.", "sd_empty" to "Not set — tap to choose",
    "no_bt" to "No Bluetooth device connected", "bt_settings" to "Open Bluetooth settings",
    "fx_ripple" to "Ripple", "fx_rainbow" to "Rainbow", "fx_sparkle" to "Sparkle", "fx_jelly" to "Jelly", "nav_style" to "Bottom bar", "nav_bar" to "Classic bar", "nav_float" to "Floating", "nav_min" to "Minimal", "contact_style" to "Contacts layout", "cs_list" to "List", "cs_grid" to "Grid", "cs_compact" to "Compact", "adjust" to "Adjust", "adjust_hint" to "Pinch to zoom, drag to move", "cancel" to "Cancel", "reset" to "Reset", "save" to "Save",
    "th_classic" to "Classic", "th_glass" to "Glass", "th_neon" to "Neon", "th_amoled" to "AMOLED", "th_gradient" to "Gradient", "key_shape" to "Key shape", "sh_circle" to "Circle", "sh_rounded" to "Rounded", "sh_square" to "Square", "sh_minimal" to "Minimal", "perf" to "Performance", "lite" to "Lite mode (weak phones)", "lite_hint" to "Turns off animations, glass, video, blur and key effects.", "screen" to "Screen", "fullscreen" to "Full screen (hide top & bottom bars)", "pip" to "Mini call window", "pip_hint" to "When you leave a call (or tap Camera) it shrinks to a small floating window. Tap it to go back.", "spam_sec" to "Spam protection", "spam_check" to "Warn me about spam calls", "auto_block" to "Auto-reject numbers I reported", "spam_hint" to "Long-press a call in Recents to report it as spam. Hidden, very short and foreign numbers are flagged as suspicious.", "spam" to "Spam", "spam_likely" to "Likely spam", "spam_maybe" to "Possible spam", "spam_warning" to "Warning, possible spam call", "report_spam" to "Report as spam", "not_spam" to "Not spam", "reported" to "Reported as spam", "unreported" to "Removed from spam", "audio" to "audio", "phone_ear" to "iPhone / Earpiece", "headset" to "Headset", "record" to "record", "camera" to "camera", "rec_note" to "Recording… Android only allows recording your microphone, so the other person may be quiet. Use speaker for better results.", "rec_fail" to "Couldn’t start recording. Allow the microphone permission, or your phone blocks it during calls.",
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
    "choose_sim" to "اختر الشريحة", "no_sim" to "لم يتم العثور على شريحة — اسمح بإذن الهاتف", "sim_sec" to "الشريحة للمكالمات", "sim_ask" to "اسأل كل مرة",
    "edge" to "إضاءة الحواف (المكالمات الواردة)", "off" to "إيقاف", "edge_rainbow" to "قوس قزح", "edge_pulse" to "نبض", "edge_comet" to "مذنّب", "edge_neon" to "نيون", "edge_color" to "اللون", "edge_width" to "السُمك", "edge_radius" to "استدارة الزوايا", "edge_speed" to "السرعة", "edge_hint" to "نصيحة: افتح \"معاينة المكالمة الواردة\" وغيّر استدارة الزوايا لحد ما الإضاءة تمشي على زوايا شاشتك بالظبط.",
    "speed_dial" to "الاتصال السريع", "sd_search" to "ابحث بالاسم أو اكتب رقم", "sd_use_number" to "استخدم الرقم", "sd_hint" to "اضغط مطولاً على 1 لـ 5 في لوحة الأرقام للاتصال فورًا. اضغط على الخانة لتختار الشخص.", "sd_empty" to "غير محدد — اضغط للاختيار",
    "no_bt" to "لا يوجد جهاز بلوتوث متصل", "bt_settings" to "فتح إعدادات البلوتوث",
    "fx_ripple" to "تموج", "fx_rainbow" to "قوس قزح", "fx_sparkle" to "شرارات", "fx_jelly" to "جيلي", "nav_style" to "الشريط السفلي", "nav_bar" to "كلاسيك", "nav_float" to "عائم", "nav_min" to "بسيط", "contact_style" to "شكل جهات الاتصال", "cs_list" to "قائمة", "cs_grid" to "شبكة", "cs_compact" to "مضغوط", "adjust" to "تعديل", "adjust_hint" to "قرّب بإصبعين واسحب للتحريك", "cancel" to "إلغاء", "reset" to "إعادة ضبط", "save" to "حفظ",
    "th_classic" to "كلاسيك", "th_glass" to "زجاجي", "th_neon" to "نيون", "th_amoled" to "أسود AMOLED", "th_gradient" to "متدرج", "key_shape" to "شكل الأزرار", "sh_circle" to "دائري", "sh_rounded" to "مستدير", "sh_square" to "مربع", "sh_minimal" to "بسيط", "perf" to "الأداء", "lite" to "الوضع الخفيف (للأجهزة الضعيفة)", "lite_hint" to "يوقف الأنيميشن والزجاج والفيديو والضبابية وتأثيرات الأزرار.", "screen" to "الشاشة", "fullscreen" to "ملء الشاشة (إخفاء الشريط العلوي والسفلي)", "pip" to "نافذة مكالمة مصغّرة", "pip_hint" to "لما تخرج من المكالمة (أو تدوس الكاميرا) تصغر لنافذة صغيرة عائمة. اضغط عليها للرجوع.", "spam_sec" to "الحماية من السبام", "spam_check" to "نبّهني من مكالمات السبام", "auto_block" to "رفض الأرقام اللي بلّغت عنها تلقائيًا", "spam_hint" to "اضغط مطولاً على مكالمة في الأخيرة للإبلاغ عنها. الأرقام المخفية والقصيرة جدًا والدولية تظهر كمشبوهة.", "spam" to "سبام", "spam_likely" to "غالبًا سبام", "spam_maybe" to "ممكن يكون سبام", "spam_warning" to "تحذير، مكالمة ممكن تكون سبام", "report_spam" to "إبلاغ كسبام", "not_spam" to "ليس سبام", "reported" to "تم الإبلاغ كسبام", "unreported" to "تمت الإزالة من السبام", "audio" to "الصوت", "phone_ear" to "سماعة الهاتف", "headset" to "سماعة سلكية", "record" to "تسجيل", "camera" to "كاميرا", "rec_note" to "جارٍ التسجيل… أندرويد يسمح بتسجيل الميكروفون فقط، فصوت الطرف التاني ممكن يكون واطي. استخدم مكبر الصوت لنتيجة أفضل.", "rec_fail" to "تعذر بدء التسجيل. اسمح بإذن الميكروفون، أو جهازك بيمنعه أثناء المكالمات.",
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
    "choose_sim" to "Choisir la SIM", "no_sim" to "Aucune SIM trouvée — autorisez l’accès Téléphone", "sim_sec" to "SIM pour les appels", "sim_ask" to "Demander à chaque fois",
    "edge" to "Éclairage des bords (appels entrants)", "off" to "Désactivé", "edge_rainbow" to "Arc-en-ciel", "edge_pulse" to "Pulsation", "edge_comet" to "Comète", "edge_neon" to "Néon", "edge_color" to "Couleur", "edge_width" to "Épaisseur", "edge_radius" to "Arrondi des coins", "edge_speed" to "Vitesse", "edge_hint" to "Astuce : ouvrez « Aperçu d’appel entrant » et ajustez l’arrondi pour suivre les coins de votre écran.",
    "speed_dial" to "Numérotation rapide", "sd_search" to "Chercher un nom ou taper un numéro", "sd_use_number" to "Utiliser le numéro", "sd_hint" to "Appui long sur 1 à 5 du clavier pour appeler. Touchez un emplacement pour choisir.", "sd_empty" to "Non défini — touchez pour choisir",
    "no_bt" to "Aucun appareil Bluetooth connecté", "bt_settings" to "Ouvrir les réglages Bluetooth",
    "fx_ripple" to "Onde pleine", "fx_rainbow" to "Arc-en-ciel", "fx_sparkle" to "Étincelles", "fx_jelly" to "Gelée", "nav_style" to "Barre du bas", "nav_bar" to "Classique", "nav_float" to "Flottante", "nav_min" to "Minimal", "contact_style" to "Affichage des contacts", "cs_list" to "Liste", "cs_grid" to "Grille", "cs_compact" to "Compact", "adjust" to "Ajuster", "adjust_hint" to "Pincez pour zoomer, glissez pour déplacer", "cancel" to "Annuler", "reset" to "Réinitialiser", "save" to "Enregistrer",
    "th_classic" to "Classique", "th_glass" to "Verre", "th_neon" to "Néon", "th_amoled" to "AMOLED", "th_gradient" to "Dégradé", "key_shape" to "Forme des touches", "sh_circle" to "Cercle", "sh_rounded" to "Arrondi", "sh_square" to "Carré", "sh_minimal" to "Minimal", "perf" to "Performances", "lite" to "Mode léger (téléphones faibles)", "lite_hint" to "Désactive animations, verre, vidéo, flou et effets.", "screen" to "Écran", "fullscreen" to "Plein écran (masquer les barres)", "pip" to "Mini fenêtre d’appel", "pip_hint" to "En quittant un appel (ou via Caméra), il se réduit en petite fenêtre flottante. Touchez-la pour revenir.", "spam_sec" to "Protection anti-spam", "spam_check" to "M’avertir des appels spam", "auto_block" to "Rejeter les numéros signalés", "spam_hint" to "Appui long sur un appel dans Récents pour le signaler. Les numéros masqués, très courts et étrangers sont suspects.", "spam" to "Spam", "spam_likely" to "Spam probable", "spam_maybe" to "Spam possible", "spam_warning" to "Attention, appel spam possible", "report_spam" to "Signaler comme spam", "not_spam" to "Pas un spam", "reported" to "Signalé comme spam", "unreported" to "Retiré des spams", "audio" to "audio", "phone_ear" to "iPhone / Écouteur", "headset" to "Casque", "record" to "enregistrer", "camera" to "caméra", "rec_note" to "Enregistrement… Android n’autorise que le micro, l’autre personne peut être faible. Utilisez le haut-parleur.", "rec_fail" to "Impossible d’enregistrer. Autorisez le micro, ou votre téléphone le bloque pendant les appels.",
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
