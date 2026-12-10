package ma.techmare.ops.data

import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** French copy, labels and formats for the app (the server speaks English; customers' text stays French). */
object Fr {
    private val exact = mapOf(
        "2FA code required" to "Code de vérification requis.",
        "8 photos maximum" to "8 photos maximum.",
        "A note needs a title" to "La note doit avoir un titre.",
        "A note needs some text" to "La note doit avoir un texte.",
        "A note with this address already exists" to "Une note existe déjà à cette adresse.",
        "Already undone" to "Déjà annulé.",
        "Change not found" to "Modification introuvable.",
        "Change your password first" to "Changez d’abord votre mot de passe.",
        "Changes can be undone for 7 days" to "Une modification s’annule pendant 7 jours seulement.",
        "Choose a category" to "Choisissez une catégorie.",
        "Choose a reason" to "Choisissez un motif.",
        "Choose a role." to "Choisissez un rôle.",
        "Create the owner account in the web backoffice first." to "Créez d’abord le compte propriétaire dans le back-office web.",
        "Enter a change, e.g. +5 or -1" to "Indiquez une variation, par ex. +5 ou -1.",
        "File too big (1 MB maximum)" to "Fichier trop lourd (1 Mo maximum).",
        "Forbidden" to "Accès refusé.",
        "Give a reason for the cancellation" to "Indiquez le motif de l’annulation.",
        "Give an asking price (you can change it later)" to "Indiquez un prix demandé (modifiable ensuite).",
        "Give the note a title" to "Donnez un titre à la note.",
        "Image too large" to "Photo trop lourde.",
        "Incorrect 2FA code." to "Code de vérification incorrect.",
        "Incorrect code. Check that your phone's clock is correct." to "Code incorrect. Vérifiez que l’heure du téléphone est juste.",
        "Incorrect email or password." to "E-mail ou mot de passe incorrect.",
        "Incorrect password or code" to "Mot de passe ou code incorrect.",
        "Invalid email." to "Adresse e-mail invalide.",
        "Invalid file" to "Fichier invalide.",
        "Login session expired. Please start again." to "La connexion a expiré. Recommencez.",
        "Name is required" to "Le nom est obligatoire.",
        "Not found" to "Introuvable.",
        "Not signed in" to "Session terminée. Reconnectez-vous.",
        "Note not found" to "Note introuvable.",
        "Nothing to change" to "Rien à modifier.",
        "Nothing to import: every row matches the store" to "Rien à importer : chaque ligne correspond déjà à la boutique.",
        "Nothing to publish" to "Rien à publier.",
        "Order not found" to "Commande introuvable.",
        "Percentage: a number between -90 and 90, not 0" to "Pourcentage : un nombre entre −90 et 90, différent de 0.",
        "Photo format not accepted" to "Format de photo non accepté.",
        "Photo too large or invalid" to "Photo trop lourde ou invalide.",
        "Price is required" to "Le prix est obligatoire.",
        "Price: a whole number of DH above 0" to "Prix : un nombre entier de DH supérieur à 0.",
        "Product not found" to "Produit introuvable.",
        "Publish the note first" to "Publiez d’abord la note.",
        "Record the cash once the order is delivered." to "Enregistrez l’argent une fois la commande livrée.",
        "Say what the unit is (model)" to "Indiquez le modèle de l’unité.",
        "Select at least one product" to "Sélectionnez au moins un produit.",
        "Someone else saved this product while you were editing it. Reload to see their change; your edits are still on screen." to "Quelqu’un d’autre a enregistré ce produit pendant votre modification. Rechargez pour voir son changement ; vos modifications restent à l’écran.",
        "Someone else saved this unit while you were editing it. Reload to see their change." to "Quelqu’un d’autre a enregistré cette unité pendant votre modification. Rechargez pour voir son changement.",
        "The file has no rows under the header" to "Le fichier n’a aucune ligne sous l’en-tête.",
        "The returns text can't be empty" to "Le texte des retours ne peut pas être vide.",
        "This email is already in use." to "Cette adresse e-mail est déjà utilisée.",
        "This photo is not freely licensed or not available" to "Cette photo n’est pas sous licence libre ou n’est plus disponible.",
        "This product already has 4 credited photos" to "Ce produit a déjà 4 photos créditées.",
        "This product is in orders: archive it instead." to "Ce produit figure dans des commandes : archivez-le plutôt.",
        "This unit is sold." to "Cette unité est vendue.",
        "This used unit is on the store and needs at least 3 photos of itself. Add another photo first, or take the unit off the store." to "Cette unité est en ligne et doit garder 3 photos d’elle-même. Ajoutez une photo d’abord, ou retirez-la de la boutique.",
        "Too many attempts. Try again in 15 minutes." to "Trop d’essais. Réessayez dans 15 minutes.",
        "Turn on two-step sign-in first (My security)" to "Activez d’abord la double authentification (Ma sécurité).",
        "Unit not found" to "Unité introuvable.",
        "Upload too large" to "Envoi trop lourd.",
        "User not found" to "Membre introuvable.",
        "Version not found" to "Version introuvable.",
        "Warranty: 1 to 60 months" to "Garantie : de 1 à 60 mois.",
        "Write something first" to "Écrivez d’abord quelque chose.",
        "You can't change your own role" to "Vous ne pouvez pas changer votre propre rôle.",
        "You can't remove your own account" to "Vous ne pouvez pas supprimer votre propre compte.",
        "Your role can't do this" to "Votre rôle ne permet pas cette action.",
        "Your role must keep two-step sign-in on" to "Votre rôle doit garder la double authentification.",
        "Password must be at least 10 characters." to "Le mot de passe doit faire au moins 10 caractères.",
        "Password is too long." to "Mot de passe trop long.",
        "Password is too simple." to "Mot de passe trop simple.",
        "2FA code required or incorrect" to "Code de vérification requis ou incorrect.",
        "Current password is incorrect" to "Mot de passe actuel incorrect.",
        "Turn on two-step sign-in in Backoffice → My security first." to "Activez d’abord la double authentification dans Ma sécurité.",
        "Your role in the store can't do this." to "Votre rôle ne permet pas cette action.",
        "1,000 rows maximum per file" to "1 000 lignes maximum par fichier.",
        "Columns not recognised. Start from Products → Export: the file needs at least « ID » or « Name »." to "Colonnes non reconnues. Partez de Produits → Exporter : le fichier doit avoir au moins « ID » ou « Name ».",
        "Image type mismatch" to "Type d’image incorrect.",
        "Invalid security token" to "Session expirée : reconnectez-vous.",
        "Invalid thumbnail" to "Miniature invalide.",
        "Only Wikimedia images can be imported" to "Seules les images Wikimedia peuvent être importées.",
        "Photo not found" to "Photo introuvable.",
        "Request not found" to "Demande introuvable.",
        "Review not found" to "Avis introuvable.",
        "Unexpected image type" to "Type d’image inattendu.",
        "Unknown action" to "Action inconnue.",
        "Unknown event" to "Événement inconnu.",
        "Unknown export" to "Export inconnu.",
        "Unknown grade" to "Grade inconnu.",
        "Unknown payment status" to "Statut de paiement inconnu.",
        "Unknown review status" to "Statut d’avis inconnu.",
        "Unknown role" to "Rôle inconnu.",
        "Unknown status" to "Statut inconnu.",
    )
    private val problems = mapOf(
        "No inspection recorded yet" to "aucune inspection",
        "No grade" to "pas de grade",
        "No price" to "pas de prix",
        "Marked « needs repair »" to "en réparation",
    )

    fun problem(p: String): String = problems[p]
        ?: Regex("(\\d+) of (\\d+) photos of the unit itself").find(p)?.let { "${it.groupValues[1]} photo(s) de l’unité sur ${it.groupValues[2]}" }
        ?: Regex("Inspection incomplete \\((\\d+) of (\\d+) checks\\)").find(p)?.let { "inspection incomplète (${it.groupValues[1]} sur ${it.groupValues[2]})" }
        ?: Regex("(\\d+) checks? not tested").find(p)?.let { "${it.groupValues[1]} contrôle(s) non testé(s)" }
        ?: p

    fun error(msg: String, code: Int = 400): String {
        exact[msg]?.let { return it }
        Regex("An order can't go from « (.+) » to « (.+) »\\.").find(msg)?.let { return "Une commande ne peut pas passer de « ${status(it.groupValues[1])} » à « ${status(it.groupValues[2])} »." }
        Regex("This order is already « (.+) »").find(msg)?.let { return "Cette commande est déjà « ${status(it.groupValues[1])} » (quelqu’un l’a modifiée). Rechargez." }
        Regex("Stock can't go below zero \\((\\d+) available\\)").find(msg)?.let { return "Le stock ne peut pas passer sous zéro (${it.groupValues[1]} disponible)." }
        Regex("(?:This used unit can't go on the store yet|Not yet): (.+)\\.").find(msg)?.let { m -> return "Pas encore publiable : " + m.groupValues[1].split(" · ").joinToString(" · ") { problem(it) } + "." }
        Regex("Inspection: describe the defect for \"(.+)\"").find(msg)?.let { return "Inspection : décrivez le défaut (${it.groupValues[1]})." }
        Regex("Inspection: say why \"(.+)\" was not tested").find(msg)?.let { return "Inspection : dites pourquoi ce n’est pas testé (${it.groupValues[1]})." }
        Regex("Can't reopen this order").find(msg)?.let { return "Impossible de rouvrir cette commande : un article a été revendu entre-temps." }
        Regex("Fix the (\\d+) row").find(msg)?.let { return "Corrigez les ${it.groupValues[1]} ligne(s) en erreur, puis rechoisissez le fichier." }
        Regex("^(?:Order|Product) (.+) not found$").find(msg)?.let { return (if (msg.startsWith("Order")) "Commande " else "Produit ") + it.groupValues[1] + " introuvable." }
        Regex("^Image download failed").find(msg)?.let { return "Le téléchargement de l’image a échoué. Réessayez." }
        Regex("^Wikimedia API error").find(msg)?.let { return "Wikimedia ne répond pas. Réessayez plus tard." }
        if (code == 403 && msg.isBlank()) return "Accès refusé."
        return msg
    }

    // ---------- labels ----------
    val ST = linkedMapOf("nouvelle" to "Nouvelle", "confirmée" to "Confirmée", "expédiée" to "En livraison", "livrée" to "Livrée", "échec" to "Échec de livraison", "retournée" to "Retournée", "annulée" to "Annulée")
    fun status(s: String) = ST[s] ?: s
    /** Allowed status moves (same as ORDER_MOVES in src/db.js). The first one is the normal next step. */
    val MOVES = mapOf(
        "nouvelle" to listOf("confirmée" to "Marquer confirmée", "annulée" to "Annuler…"),
        "confirmée" to listOf("expédiée" to "Remettre au livreur", "annulée" to "Annuler…", "nouvelle" to "Revenir à « Nouvelle »"),
        "expédiée" to listOf("livrée" to "Marquer livrée", "échec" to "Échec de livraison…", "confirmée" to "Revenir à « Confirmée »"),
        "échec" to listOf("expédiée" to "Relancer la livraison", "retournée" to "Colis revenu…"),
        "livrée" to listOf("expédiée" to "Finalement pas livrée"),
        "annulée" to listOf("nouvelle" to "Rouvrir"),
        "retournée" to emptyList(),
    )
    val NEXT = mapOf("nouvelle" to ("confirmée" to "Confirmer"), "confirmée" to ("expédiée" to "Remettre au livreur"), "expédiée" to ("livrée" to "Livrée"), "échec" to ("expédiée" to "Relancer"))
    val PAY = linkedMapOf("attente" to "Espèces en attente", "coursier" to "Chez le livreur", "reçu" to "Espèces reçues")
    val CAT = linkedMapOf("boitier" to "Boîtiers", "objectif" to "Objectifs", "audio" to "Audio", "eclairage" to "Éclairage", "support" to "Trépieds et stabilisateurs", "accessoire" to "Accessoires")
    val TYPES = mapOf(
        "boitier" to linkedMapOf("hybride" to "Hybride", "reflex" to "Reflex", "action" to "Caméra d’action / vlog"),
        "objectif" to linkedMapOf("zoom" to "Zoom", "fixe" to "Focale fixe"),
        "audio" to linkedMapOf("micro" to "Microphone"),
        "eclairage" to linkedMapOf("led" to "LED", "flash" to "Flash"),
        "support" to linkedMapOf("trepied" to "Trépied", "stabilisateur" to "Stabilisateur"),
        "accessoire" to linkedMapOf("batterie" to "Batterie", "carte" to "Carte mémoire", "sac" to "Sac", "filtre" to "Filtre"),
    )
    val MOUNTS = linkedMapOf("sony-e" to "Sony E", "canon-rf" to "Canon RF", "canon-ef" to "Canon EF", "nikon-z" to "Nikon Z", "nikon-f" to "Nikon F", "fujifilm-x" to "Fujifilm X")
    val SENSORS = linkedMapOf("ff" to "Plein format", "apsc" to "APS-C")
    val GRADES = linkedMapOf("" to "— choisir —", "comme-neuf" to "Comme neuf", "excellent" to "Excellent", "bon" to "Bon", "use" to "Bien utilisé")
    val STAGE = linkedMapOf("awaiting" to "À inspecter", "inspecting" to "Inspection en cours", "repair" to "En réparation", "photos" to "Photos à faire", "ready" to "Prête à publier", "live" to "En ligne", "reserved" to "Réservée", "sold" to "Vendue")
    val BUY = linkedMapOf("new" to "Nouvelle", "contacted" to "Contactée", "bought" to "Achetée", "declined" to "Refusée")
    val REASONS = linkedMapOf("received" to "Reçu", "correction" to "Correction de comptage", "damaged" to "Endommagé ou perdu", "return" to "Retour en stock")
    val LEDGER = mapOf("order" to "Commande", "cancelled" to "Commande annulée", "returned" to "Colis retourné", "reopened" to "Commande rouverte", "edit" to "Modifié dans la fiche") + REASONS
    val KIND = linkedMapOf("unit" to "Photo d’unité", "product" to "Photo produit", "credited" to "Créditée (Commons)", "demo" to "Illustration démo", "orphan" to "Inutilisée")
    val ROLE = linkedMapOf("owner" to "Propriétaire", "admin" to "Admin", "inventory" to "Stock", "orders" to "Commandes", "content" to "Contenu", "staff" to "Staff (avant les rôles)")
    val PERM = linkedMapOf(
        "orders" to "Voir les commandes et les clients", "orders.edit" to "Modifier les commandes (statut, paiement, livraison, appels)",
        "products" to "Modifier les produits et le stock", "costs" to "Voir coûts, numéros de série et marges", "units" to "Réceptionner, inspecter et publier les occasions",
        "buyins" to "Traiter les demandes de rachat", "reviews" to "Modérer les avis", "content" to "Modifier accueil, notes et pages", "publish" to "Publier accueil, notes et pages",
        "commerce" to "Modifier les règles commerce", "delete" to "Archiver ou supprimer des produits", "audit" to "Voir le journal d’activité", "team" to "Gérer l’équipe",
    )
    val BULK = linkedMapOf("show" to "Mettre en ligne", "hide" to "Masquer de la boutique", "price_pct" to "Changer le prix de %", "price_set" to "Fixer le prix", "old_price_clear" to "Retirer le prix barré", "category" to "Changer de rayon", "archive" to "Archiver", "import" to "Import CSV")
    val SECTIONS = mapOf("categories" to "Rayons", "best" to "Sélection / meilleures ventes", "used" to "Occasion vérifiée", "new" to "Nouveautés", "promo" to "Bandeau promo", "brands" to "Marques", "trust" to "Acheter sans risque", "guides" to "Notes (guides d’achat)", "reviews" to "Avis clients", "faq" to "FAQ (4 questions)")
    val SF_KEYS = mapOf("site_announce" to "bandeau d’annonce", "site_hero_title" to "titre du hero", "site_hero_text" to "texte du hero", "site_hero_product" to "photo du hero", "site_featured" to "produits mis en avant", "site_sections" to "sections", "site_brands" to "ordre des marques", "site_promo_on" to "bandeau promo", "site_promo_title" to "titre promo", "site_promo_text" to "texte promo", "site_promo_cta" to "bouton promo", "site_promo_url" to "lien promo", "site_promo_product" to "photo promo", "site_promo_from" to "début promo", "site_promo_to" to "fin promo", "site_instagram" to "Instagram", "site_tiktok" to "TikTok", "site_new_note" to "mention neuf", "site_founder_quote" to "citation du fondateur", "site_founder_text" to "texte fondateur", "site_founder_short" to "texte fondateur (téléphone)", "site_about_title" to "titre À propos", "site_about_intro" to "introduction À propos", "site_about_offer" to "offre À propos")
    val ALERTS = mapOf("order" to "Nouvelle commande", "failed" to "Livraison échouée", "soldout" to "Un produit neuf passe en rupture", "buyin" to "Demande de rachat", "review" to "Nouvel avis", "restock" to "Un client demande un réassort", "backinstock" to "Retour en stock avec clients en attente")
    val AKIND = linkedMapOf("security" to "Connexions et sécurité", "orders" to "Commandes", "products" to "Produits et stock", "units" to "Occasions et rachats", "storefront" to "Vitrine", "team" to "Équipe", "settings" to "Réglages", "claude" to "Claude")
    val ACTIONS = mapOf(
        "login.ok" to "Connexion", "login.failed" to "Échec de connexion", "login.locked" to "Compte bloqué", "login.bad2fa" to "Mauvais code 2FA", "logout" to "Déconnexion",
        "setup.owner_created" to "Compte propriétaire créé", "password.changed" to "Mot de passe modifié", "2fa.enabled" to "2FA activée", "2fa.disabled" to "2FA désactivée",
        "session.revoked" to "Appareil déconnecté", "2fa.recovery_used" to "Code de secours utilisé", "2fa.recovery_new" to "Nouveaux codes de secours", "user.role" to "Rôle modifié",
        "storefront.published" to "Page d’accueil publiée", "storefront.discarded" to "Brouillon d’accueil jeté", "storefront.restored" to "Ancienne page d’accueil remise en brouillon",
        "note.created" to "Note créée", "note.publish" to "Note publiée", "note.hide" to "Note masquée", "note.show" to "Note affichée", "note.discard" to "Brouillon de note jeté", "note.restore" to "Ancienne note remise en brouillon", "note.order" to "Notes réordonnées", "note.saved" to "Brouillon de note enregistré",
        "commerce.updated" to "Règles commerce modifiées", "bulk.applied" to "Modification groupée", "bulk.undone" to "Modification groupée annulée", "export.csv" to "CSV exporté", "alerts.updated" to "Alertes Telegram modifiées",
        "order.payment" to "Paiement mis à jour", "order.event" to "Appel ou note de commande", "order.delivery" to "Détails de livraison", "stock.adjusted" to "Stock ajusté",
        "product.archived" to "Produit archivé", "product.restored" to "Produit restauré", "unit.intake" to "Unité réceptionnée", "unit.updated" to "Unité mise à jour", "unit.published" to "Unité publiée", "unit.unpublished" to "Unité retirée de la boutique",
        "import.applied" to "Import CSV", "media.deleted" to "Photo supprimée", "media.moved" to "Photos déplacées vers R2", "product.created" to "Produit ajouté", "product.updated" to "Produit modifié", "product.deleted" to "Produit supprimé",
        "order.status" to "Statut de commande modifié", "user.created" to "Membre ajouté", "user.deleted" to "Membre retiré", "user.reset" to "Mot de passe réinitialisé",
        "review.status" to "Avis modéré", "demo.loaded" to "Produits de démo ajoutés", "settings.updated" to "Réglages modifiés", "photo.imported" to "Photo importée", "buyin.status" to "Demande de rachat mise à jour",
        "demo.removed" to "Produits de démo retirés", "app.connected" to "App connectée", "app.revoked" to "App déconnectée",
    )
    fun action(a: String) = ACTIONS[a] ?: if (a.startsWith("mcp.")) "Claude : " + a.removePrefix("mcp.").replace('_', ' ') else a

    /** Inspection checklists per category (src/inspection.js), with the French labels customers see. */
    val CHECKS = mapOf(
        "boitier" to listOf("sensor" to "Capteur", "shutter" to "Obturateur", "screen" to "Écran et viseur", "buttons" to "Boutons, molettes et prises", "autofocus" to "Autofocus", "battery" to "Batterie et charge"),
        "objectif" to listOf("glass" to "Lentilles", "fungus" to "Champignons", "haze" to "Voile", "scratches" to "Rayures", "aperture" to "Diaphragme", "autofocus" to "Autofocus", "stabilization" to "Stabilisation"),
        "audio" to listOf("sound" to "Son, sans souffle ni grésillement", "connectors" to "Connectique", "power" to "Alimentation", "controls" to "Commandes"),
        "eclairage" to listOf("output" to "Allumage et puissance", "color" to "Température de couleur", "fan" to "Ventilation", "controls" to "Commandes et télécommande"),
        "support" to listOf("locks" to "Verrouillages", "movement" to "Mouvements", "motors" to "Moteurs et calibration", "parts" to "Patins, plateau et vis"),
        "accessoire" to listOf("works" to "Fonctionnement", "body" to "Boîtier et contacts"),
    )
    val RESULTS = linkedMapOf("ok" to "OK", "defect" to "Défaut", "na" to "N/A", "nt" to "Non testé")

    // ---------- formats ----------
    private val nf = NumberFormat.getIntegerInstance(Locale.FRANCE)
    fun num(n: Number?) = if (n == null) "—" else nf.format(n).replace(' ', ' ').replace(' ', ' ')
    fun dh(n: Number?) = if (n == null) "—" else "${num(n)} DH"

    private val zone: ZoneId = ZoneId.systemDefault()
    private val sqlFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val MONTHS = listOf("janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc.")
    /** Server times are UTC « yyyy-MM-dd HH:mm:ss ». */
    fun parse(s: String?): LocalDateTime? = runCatching { LocalDateTime.parse(s!!.take(19), sqlFmt).atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime() }.getOrNull()
    fun whenStr(s: String?): String {
        val t = parse(s) ?: return "—"
        val today = LocalDate.now(zone)
        val hm = "%02d:%02d".format(t.hour, t.minute)
        return when (t.toLocalDate()) {
            today -> "Aujourd’hui $hm"
            today.minusDays(1) -> "Hier $hm"
            else -> "${t.dayOfMonth} ${MONTHS[t.monthValue - 1]}${if (t.year != today.year) " " + t.year else ""} $hm"
        }
    }
    fun day(s: String?): String { val t = parse(s) ?: return "—"; return "${t.dayOfMonth} ${MONTHS[t.monthValue - 1]}" }
    fun dateLabel(iso: String?): String = runCatching { val d = LocalDate.parse(iso!!.take(10)); "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}" }.getOrDefault(iso ?: "—")
    fun minutesSince(s: String?): Long { val t = parse(s) ?: return 0; return Duration.between(t, LocalDateTime.now(zone)).toMinutes() }
    fun ago(s: String?): String { val m = minutesSince(s); return if (m < 60) "$m min" else if (m < 1440) "${m / 60} h ${"%02d".format(m % 60)}" else "${m / 1440} j" }
    fun isoDay(daysAgo: Long = 0): String = LocalDate.now(zone).minusDays(daysAgo).toString()

    fun intl(phone: String): String { val d = phone.filter { it.isDigit() }.removePrefix("00"); return if (d.startsWith("0")) "212" + d.drop(1) else d }
    fun firstName(n: String) = n.trim().split(" ").firstOrNull().orEmpty()
}
