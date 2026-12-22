package cantine;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cantine.Web.esc;

/** Espace élève : inscription, menus à commander, commandes, paiements et profil. */
public class PagesEleve {
    private final CantineService s;

    public PagesEleve(CantineService service) {
        this.s = service;
    }

    private interface Action {
        String run() throws Exception;
    }

    private void action(HttpExchange ex, String retour, Action act) throws IOException {
        try {
            Web.retour(ex, retour, true, act.run());
        } catch (IllegalArgumentException e) {
            Web.retour(ex, retour, false, e.getMessage());
        } catch (SQLException e) {
            Web.retour(ex, retour, false, "Erreur de base de données : " + e.getMessage());
        } catch (Exception e) {
            Web.retour(ex, retour, false, "Erreur : " + e);
        }
    }

    /** Adresses de retour autorisées après une commande (évite les redirections vers un autre site). */
    private static String retourSur(Map<String, String> f) {
        String r = Web.v(f, "retour");
        return r.equals("/e/accueil") || r.equals("/e/commandes") ? r : "/e/menus";
    }

    private static String champ(String libelle, String controle) {
        return "<label>" + esc(libelle) + "\n" + controle + "</label>\n";
    }

    private static String statEleve(String classe, String icone, String valeur, String libelle, String lien) {
        return "<a class=\"stat " + classe + "\" href=\"" + lien + "\"><span class=\"puce\">" + Web.icone(icone)
                + "</span><span class=\"valeur\">" + esc(valeur) + "</span><span class=\"libelle\">" + esc(libelle)
                + "</span></a>\n";
    }

    private static String classeStatut(String statut) {
        if ("SERVI".equals(statut)) return "ok";
        if ("RESERVE".equals(statut)) return "info";
        if ("ANNULE".equals(statut) || "ABSENT".equals(statut)) return "ko";
        return "neutre";
    }

    private static String libelleStatut(String statut) {
        switch (statut) {
            case "RESERVE": return "Commandé";
            case "SERVI": return "Servi";
            case "ANNULE": return "Annulé";
            case "ABSENT": return "Absent";
            default: return statut;
        }
    }

    // ==================================================================
    // INSCRIPTION (publique)
    // ==================================================================
    public void inscriptionForm(HttpExchange ex) throws IOException {
        Web.html(ex, Web.pageInscription(Web.query(ex).get("err")));
    }

    public void inscriptionPost(HttpExchange ex) throws Exception {
        Map<String, String> f = Web.form(ex);
        try {
            String nom = req(f, "nom", "Le nom"), prenom = req(f, "prenom", "Le prénom"), classe = req(f, "classe", "La classe");
            String username = req(f, "username", "L'identifiant");
            String mdp = f.getOrDefault("password", "");
            if (!mdp.equals(f.getOrDefault("confirmation", ""))) throw new IllegalArgumentException("La confirmation ne correspond pas au mot de passe.");
            s.verifierIdentifiant(username, -1);
            CantineService.verifierMotDePasse(mdp);
            s.ajouterEleve(new Eleve(0, nom, prenom, classe, Web.v(f, "contact"), username, Admin.hacher(mdp)));
            Eleve e = s.connecterEleve(username, mdp);
            Web.ouvrirSessionEleve(ex, e.getId());
            Web.redirect(ex, "/e/accueil?ok=" + URLEncoder.encode("Compte créé. Bienvenue " + prenom + " ! Rechargez votre solde pour commander.", StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            Web.redirect(ex, "/inscription?err=" + URLEncoder.encode(e.getMessage(), StandardCharsets.UTF_8));
        }
    }

    private static String req(Map<String, String> f, String cle, String nom) {
        String v = Web.v(f, cle);
        if (v.isEmpty()) throw new IllegalArgumentException(nom + " est obligatoire.");
        return v;
    }

    // ==================================================================
    // CARTE D'UN MENU (photo, ingrédients, bouton de commande)
    // ==================================================================
    private String carteMenu(Menu m, Eleve e, double solde, Map<LocalDate, Repas> actifs, String retour) {
        Repas duJour = actifs.get(m.getDate().toLocalDate());
        StringBuilder h = new StringBuilder("<article class=\"menu-carte\">\n");
        h.append(Web.photo(m, "grande"));
        h.append("<div class=\"menu-corps\"><span class=\"badge info\">").append(esc(Web.libelle(m.getTypeRepas())))
                .append(" • Déjeuner</span><h3>").append(esc(m.getDescription())).append("</h3>\n")
                .append("<p class=\"etiquette\">Ingrédients</p>").append(Web.ingredients(m))
                .append("<div class=\"menu-pied\"><span class=\"prix\">").append(Web.ar(m.getPrix())).append("</span>");
        if (duJour != null && duJour.getMenuId() == m.getId()) {
            h.append("<span class=\"badge ok\">Commandé</span>");
            if ("RESERVE".equals(duJour.getStatut())) {
                h.append("<form class=\"inline\" method=\"post\" action=\"/e/annuler\"><input type=\"hidden\" name=\"id\" value=\"")
                        .append(duJour.getId()).append("\"><input type=\"hidden\" name=\"retour\" value=\"").append(retour)
                        .append("\"><button type=\"submit\" class=\"danger small\">Annuler</button></form>");
            }
        } else if (duJour != null) {
            h.append("<span class=\"badge neutre\">Déjà un repas ce jour</span>");
        } else if (solde < m.getPrix()) {
            h.append("<a class=\"bouton secondaire small\" href=\"/e/paiements\">Solde insuffisant : recharger</a>");
        } else {
            h.append("<form class=\"inline\" method=\"post\" action=\"/e/commander\"><input type=\"hidden\" name=\"menu\" value=\"")
                    .append(m.getId()).append("\"><input type=\"hidden\" name=\"retour\" value=\"").append(retour)
                    .append("\"><button type=\"submit\">Commander</button></form>");
        }
        return h.append("</div></div>\n</article>\n").toString();
    }

    private Map<LocalDate, Repas> repasActifs(Eleve e) throws SQLException {
        Map<LocalDate, Repas> m = new HashMap<>();
        for (Repas r : s.listerRepas(e.getId())) if (!"ANNULE".equals(r.getStatut())) m.put(r.getDateRepas().toLocalDate(), r);
        return m;
    }

    // ==================================================================
    // ACCUEIL
    // ==================================================================
    public void accueil(HttpExchange ex, Eleve e) throws Exception {
        Map<String, String> q = Web.query(ex);
        double solde = s.calculerSolde(e.getId());
        LocalDate auj = LocalDate.now();
        List<Repas> repas = s.listerRepas(e.getId());
        int aVenir = 0, servis = 0;
        for (Repas r : repas) {
            if ("SERVI".equals(r.getStatut())) servis++;
            if ("RESERVE".equals(r.getStatut()) && !r.getDateRepas().toLocalDate().isBefore(auj)) aVenir++;
        }
        double totalPaye = 0;
        for (Paiement p : s.listerPaiements(e.getId())) totalPaye += p.getMontant();

        StringBuilder h = new StringBuilder();
        h.append("<section class=\"hero\">\n<div class=\"hero-texte\"><p class=\"bienvenue\">Bonjour,</p><h1>")
                .append(esc(e.getPrenom())).append(" <b>").append(esc(e.getNom())).append("</b></h1>"
                        + "<p class=\"accroche\">Classe ").append(esc(e.getClasse()))
                .append(" • Choisissez votre menu du déjeuner et commandez en quelques clics.</p></div>\n"
                        + "<p class=\"bon-appetit\">Bon appétit !</p>\n</section>\n");
        h.append("<div class=\"stats\">\n")
                .append(statEleve("vert", "carte", Web.ar(solde), "Mon solde", "/e/paiements"))
                .append(statEleve("violet", "fourchette", String.valueOf(aVenir), "Repas commandés à venir", "/e/commandes"))
                .append(statEleve("orange", "coche", String.valueOf(servis), "Repas servis", "/e/commandes"))
                .append(statEleve("bleu", "carte", Web.ar(totalPaye), "Total rechargé", "/e/paiements"))
                .append("</div>\n");

        List<Menu> duJour = s.rechercherMenuParDate(Date.valueOf(auj));
        duJour.sort(java.util.Comparator.comparing(Menu::getTypeRepas));
        Map<LocalDate, Repas> actifs = repasActifs(e);
        h.append("<section class=\"carte\">\n<div class=\"carte-tete\"><h2><span class=\"puce petite\">").append(Web.icone("calendrier"))
                .append("</span>Déjeuner d'aujourd'hui</h2><a class=\"pilule lien-pilule\" href=\"/e/menus\">Tous les menus ")
                .append(Web.icone("fleche")).append("</a></div>\n");
        if (duJour.isEmpty()) {
            h.append("<p class=\"vide\">Aucun menu n'est prévu aujourd'hui. Consultez les prochains jours.</p>\n");
        } else {
            h.append("<div class=\"menus-grille\">\n");
            for (Menu m : duJour) h.append(carteMenu(m, e, solde, actifs, "/e/accueil"));
            h.append("</div>\n");
        }
        h.append("</section>\n");
        Web.html(ex, Web.pageEleve("Accueil", "e/accueil", e, solde, q, h.toString()));
    }

    // ==================================================================
    // COMMANDER : menus des prochains jours
    // ==================================================================
    public void menus(HttpExchange ex, Eleve e) throws Exception {
        Map<String, String> q = Web.query(ex);
        double solde = s.calculerSolde(e.getId());
        LocalDate auj = LocalDate.now();
        Map<LocalDate, Repas> actifs = repasActifs(e);
        List<Menu> tous = s.listerMenus();
        java.util.TreeMap<LocalDate, java.util.List<Menu>> parJour = new java.util.TreeMap<>();
        for (Menu m : tous) {
            LocalDate d = m.getDate().toLocalDate();
            if (!d.isBefore(auj)) parJour.computeIfAbsent(d, k -> new java.util.ArrayList<>()).add(m);
        }
        StringBuilder h = new StringBuilder("<h1>Commander un repas</h1>\n");
        h.append("<p class=\"aide\">Un déjeuner par jour, trois menus au choix. La commande est payée avec votre solde "
                + "(<a class=\"lien\" href=\"/e/paiements\">recharger</a>). Vous pouvez annuler tant que le repas n'est pas servi : "
                + "le montant revient sur votre solde.</p>\n");
        if (parJour.isEmpty()) {
            h.append("<section class=\"carte\"><p class=\"vide\">Aucun menu disponible pour le moment. Revenez bientôt !</p></section>\n");
        }
        for (Map.Entry<LocalDate, java.util.List<Menu>> jour : parJour.entrySet()) {
            java.util.List<Menu> l = jour.getValue();
            l.sort(java.util.Comparator.comparing(Menu::getTypeRepas));
            Repas deja = actifs.get(jour.getKey());
            h.append("<section class=\"carte\">\n<div class=\"carte-tete\"><h2><span class=\"puce petite\">").append(Web.icone("calendrier"))
                    .append("</span>").append(esc(Web.jourLisible(jour.getKey()))).append("</h2>")
                    .append(deja == null ? "" : "<span class=\"pilule\">" + Web.icone("coche") + "Déjeuner commandé</span>")
                    .append("</div>\n<div class=\"menus-grille\">\n");
            for (Menu m : l) h.append(carteMenu(m, e, solde, actifs, "/e/menus"));
            h.append("</div>\n</section>\n");
        }
        Web.html(ex, Web.pageEleve("Commander un repas", "e/menus", e, solde, q, h.toString()));
    }

    public void commander(HttpExchange ex, Eleve e) throws IOException {
        Map<String, String> f;
        try {
            f = Web.form(ex);
        } catch (IOException io) {
            throw io;
        }
        action(ex, retourSur(f), () -> {
            int menuId = Web.entier(Web.v(f, "menu"), "Menu");
            Menu m = s.trouverMenu(menuId);
            s.commander(e.getId(), menuId);
            return "Commande enregistrée : " + (m == null ? "" : Web.libelle(m.getTypeRepas()) + " pour " + Web.jourLisible(m.getDate().toLocalDate()).toLowerCase() + " (" + Web.ar(m.getPrix()) + ").");
        });
    }

    public void annuler(HttpExchange ex, Eleve e) throws IOException {
        Map<String, String> f = Web.form(ex);
        action(ex, retourSur(f), () -> {
            s.annulerCommande(e.getId(), Web.entier(Web.v(f, "id"), "Identifiant"));
            return "Commande annulée. Le montant est revenu sur votre solde.";
        });
    }

    // ==================================================================
    // MES COMMANDES
    // ==================================================================
    public void commandes(HttpExchange ex, Eleve e) throws Exception {
        Map<String, String> q = Web.query(ex);
        double solde = s.calculerSolde(e.getId());
        LocalDate auj = LocalDate.now();
        StringBuilder h = new StringBuilder("<h1>Mes commandes</h1>\n<section class=\"carte\">\n");
        List<Repas> liste = s.listerRepas(e.getId());
        if (liste.isEmpty()) {
            h.append("<p class=\"vide\">Vous n'avez encore rien commandé.</p>\n<p><a class=\"bouton\" href=\"/e/menus\">Commander un repas</a></p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Date</th><th>Menu</th><th class=\"num\">Prix</th>"
                    + "<th>Statut</th><th>Action</th></tr></thead>\n<tbody>\n");
            for (Repas r : liste) {
                Menu m = s.trouverMenu(r.getMenuId());
                h.append("<tr><td>").append(esc(Web.jourLisible(r.getDateRepas().toLocalDate()))).append("<br><small class=\"aide\">")
                        .append(r.getDateRepas()).append("</small></td><td><div class=\"ligne-menu\">")
                        .append(m == null ? "" : Web.photo(m, "mini")).append("<span>").append(esc(r.getDescriptionMenu())).append("</span></div></td>")
                        .append("<td class=\"num\">").append(m == null ? "" : Web.ar(m.getPrix()))
                        .append("</td><td><span class=\"badge ").append(classeStatut(r.getStatut())).append("\">")
                        .append(esc(libelleStatut(r.getStatut()))).append("</span></td><td class=\"actions\">");
                if ("RESERVE".equals(r.getStatut()) && !r.getDateRepas().toLocalDate().isBefore(auj)) {
                    h.append("<form class=\"inline\" method=\"post\" action=\"/e/annuler\" onsubmit=\"return confirm('Annuler cette commande ?');\">"
                            + "<input type=\"hidden\" name=\"id\" value=\"").append(r.getId())
                            .append("\"><input type=\"hidden\" name=\"retour\" value=\"/e/commandes\">"
                                    + "<button type=\"submit\" class=\"danger small\">Annuler</button></form>");
                }
                h.append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n");
        Web.html(ex, Web.pageEleve("Mes commandes", "e/commandes", e, solde, q, h.toString()));
    }

    // ==================================================================
    // PAIEMENTS : recharge par mobile money (simulation) + historique
    // ==================================================================
    public void paiements(HttpExchange ex, Eleve e) throws Exception {
        Map<String, String> q = Web.query(ex);
        double solde = s.calculerSolde(e.getId());
        StringBuilder h = new StringBuilder("<h1>Paiements</h1>\n<div class=\"duo\">\n");

        h.append("<section class=\"carte\">\n<h2>Recharger mon compte</h2>\n"
                + "<p class=\"aide\">Votre solde actuel : <b>").append(Web.ar(solde)).append("</b>. Chaque commande est déduite de ce solde.</p>\n"
                + "<p class=\"flash info\">Mode démonstration : le paiement mobile est simulé, aucun argent réel n'est prélevé.</p>\n"
                + "<form class=\"grille\" method=\"post\" action=\"/e/payer\">\n");
        StringBuilder modes = new StringBuilder("<select name=\"mode\" required>");
        for (String m : CantineService.MODES_MOBILE) modes.append("<option value=\"").append(m).append("\">").append(Web.modeLisible(m)).append("</option>");
        modes.append("</select>");
        h.append(champ("Opérateur", modes.toString()))
                .append(champ("Numéro de téléphone", "<input type=\"tel\" name=\"telephone\" inputmode=\"numeric\" placeholder=\"034 12 345 67\" required>"))
                .append(champ("Montant (Ar)", "<input type=\"number\" id=\"montant\" name=\"montant\" min=\"500\" max=\"1000000\" step=\"100\" required>"))
                .append("<div class=\"rapides\">");
        for (int v : new int[] { 2000, 5000, 10000, 20000 })
            h.append("<button type=\"button\" class=\"secondaire small\" onclick=\"document.getElementById('montant').value=").append(v)
                    .append("\">").append(Web.ar(v)).append("</button>");
        h.append("</div>\n<div class=\"boutons\"><button type=\"submit\">Payer</button></div>\n</form>\n</section>\n");

        h.append("<section class=\"carte\">\n<h2>Mon solde</h2>\n<p class=\"solde-grand")
                .append(solde < 0 ? " negatif" : "").append("\">").append(Web.ar(solde)).append("</p>\n"
                        + "<p class=\"aide\">Solde = total rechargé - prix des repas commandés (réservés ou servis). "
                        + "Une commande annulée est remboursée sur le solde.</p>\n"
                        + "<p><a class=\"bouton secondaire\" href=\"/e/menus\">Commander un repas</a></p>\n</section>\n</div>\n");

        h.append("<section class=\"carte\">\n<h2>Historique de mes paiements</h2>\n");
        List<Paiement> liste = s.listerPaiements(e.getId());
        if (liste.isEmpty()) {
            h.append("<p class=\"vide\">Aucun paiement pour le moment.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Date</th><th>Mode</th><th>Référence</th>"
                    + "<th class=\"num\">Montant</th></tr></thead>\n<tbody>\n");
            for (Paiement p : liste) {
                h.append("<tr><td>").append(p.getDatePaiement()).append("</td><td>").append(esc(Web.modeLisible(p.getModePaiement())))
                        .append("</td><td>").append(p.getReference().isEmpty() ? "-" : esc(p.getReference()))
                        .append("</td><td class=\"num\">").append(Web.ar(p.getMontant())).append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n");
        Web.html(ex, Web.pageEleve("Paiements", "e/paiements", e, solde, q, h.toString()));
    }

    public void payer(HttpExchange ex, Eleve e) throws IOException {
        action(ex, "/e/paiements", () -> {
            Map<String, String> f = Web.form(ex);
            double montant = Web.nombre(Web.v(f, "montant"), "Le montant");
            String ref = s.recharger(e.getId(), montant, Web.v(f, "mode"), Web.v(f, "telephone"));
            return "Paiement de " + Web.ar(montant) + " réussi (référence " + ref + "). Votre solde est mis à jour.";
        });
    }

    // ==================================================================
    // PROFIL
    // ==================================================================
    public void profil(HttpExchange ex, Eleve e) throws Exception {
        Map<String, String> q = Web.query(ex);
        double solde = s.calculerSolde(e.getId());
        String h = "<h1>Mon profil</h1>\n<div class=\"duo\">\n<section class=\"carte\">\n<h2>Mes informations</h2>\n"
                + "<dl class=\"infos\"><dt>Nom</dt><dd>" + esc(e.getNom()) + "</dd><dt>Prénom</dt><dd>" + esc(e.getPrenom())
                + "</dd><dt>Classe</dt><dd>" + esc(e.getClasse()) + "</dd><dt>Identifiant</dt><dd>" + esc(e.getUsername())
                + "</dd><dt>Contact parent</dt><dd>" + (e.getContactParent().isEmpty() ? "-" : esc(e.getContactParent())) + "</dd></dl>\n"
                + "<p class=\"aide\">Pour corriger ces informations, adressez-vous à l'administration.</p>\n</section>\n"
                + "<section class=\"carte\">\n<h2>Changer mon mot de passe</h2>\n"
                + "<form class=\"grille\" method=\"post\" action=\"/e/profil/motdepasse\">\n"
                + champ("Mot de passe actuel", "<input type=\"password\" name=\"ancien\" required autocomplete=\"current-password\">")
                + champ("Nouveau mot de passe (6 caractères minimum)", "<input type=\"password\" name=\"nouveau\" minlength=\"6\" required autocomplete=\"new-password\">")
                + champ("Confirmer le nouveau mot de passe", "<input type=\"password\" name=\"confirmation\" minlength=\"6\" required autocomplete=\"new-password\">")
                + "<div class=\"boutons\"><button type=\"submit\">Changer le mot de passe</button></div>\n</form>\n</section>\n</div>\n";
        Web.html(ex, Web.pageEleve("Mon profil", "e/profil", e, solde, q, h));
    }

    public void motDePasse(HttpExchange ex, Eleve e) throws IOException {
        action(ex, "/e/profil", () -> {
            Map<String, String> f = Web.form(ex);
            if (!f.getOrDefault("nouveau", "").equals(f.getOrDefault("confirmation", "")))
                throw new IllegalArgumentException("La confirmation ne correspond pas au nouveau mot de passe.");
            s.changerMotDePasseEleve(e.getId(), f.getOrDefault("ancien", ""), f.getOrDefault("nouveau", ""));
            return "Mot de passe modifié.";
        });
    }
}
