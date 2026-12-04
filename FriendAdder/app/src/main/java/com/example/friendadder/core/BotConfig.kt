package com.example.friendadder.core

data class Labels(
    val addButton: Set<String> = setOf(
        "Ajouter", "Ajouter ami", "Ajouter comme ami(e)", "Ajouter comme ami", "Ajouter en ami",
        "Add friend", "Agregar", "Agregar a mis amigos", "إضافة صديق"
    ),
    val addPatterns: List<String> = listOf(
        "ajouter ami( ?e)?s?",
        "ajouter( .{1,40})? (comme|en|a mes|a vos) ami( ?e)?s?",
        "add( .{1,40})? as (a )?friend",
        "agregar( .{1,40})? como amigo",
        "اضافة .{1,40} كصديق",
        "اضافة كصديق"
    ),
    // Exact labels: never treat arbitrary text containing "cancel" as an action.
    val cancelInvitationButton: Set<String> = setOf(
        "Annuler l’invitation", "Annuler l'invitation", "Cancel invitation"
    ),
    val targetTitles: Set<String> = setOf(
        "Réactions", "Reactions", "Membres", "Members",
        "Reacciones", "Miembros", "التفاعلات", "الأعضاء"
    ),
    val sentInvitationTitles: Set<String> = setOf(
        "Invitations envoyées", "Sent invitations", "Invitations sent", "الطلبات المرسلة"
    ),
    val errorDialog: Set<String> = setOf(
        "Impossible d'envoyer l'invitation", "Impossible d'envoyer",
        "ne connaissez peut-être pas cette personne", "ne connaissiez peut-être pas cette personne",
        "ne peux pas ajouter", "ne pouvez pas ajouter", "impossible d'ajouter",
        "can't add", "cannot add", "unable to add", "can't send", "unable to send",
        "no puedes agregar", "لا يمكنك إضافة"
    ),
    val okButton: Set<String> = setOf(
        "OK", "Okay", "D'accord", "Fermer", "Close", "Aceptar", "موافق", "حسنًا"
    )
)

data class BotConfig(
    val facebookPackages: Set<String> = setOf("com.facebook.katana", "com.facebook.lite"),
    val requireTargetScreen: Boolean = true,
    val titleZoneRatio: Float = 0.18f,
    val startDelayMs: Long = 1_500L,
    val idleDelayMs: Long = 1_500L,
    val afterAddDelayMs: LongRange = 2_500L..3_500L,
    val afterDialogDelayMs: LongRange = 1_200L..1_800L,
    val afterScrollDelayMs: LongRange = 2_000L..3_000L,
    val maxAddsPerSession: Int = 100,
    val maxConsecutiveFailures: Int = 3,
    val maxStaleScrolls: Int = 3,
    val labels: Labels = Labels()
)
