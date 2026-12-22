package cantine;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static cantine.Web.esc;

/** Toutes les pages du site : chaque méthode construit une page HTML ou traite un formulaire. */
public class Pages {
    private static final String[] STATUTS = { "SERVI", "RESERVE", "ANNULE", "ABSENT" };
    private static final String[] MODES = { "ESPECES", "MOBILE_MONEY", "VIREMENT" };

    private final CantineService s;

    public Pages(CantineService service) {
        this.s = service;
        Web.alertes = () -> {
            try {
                return s.nombreDettes();
            } catch (SQLException e) {
                return 0;
            }
        };
    }

    /** Traitement d'un formulaire : retourne le message de réussite, ou lève une erreur. */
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

    private static String obligatoire(Map<String, String> f, String cle, String nom) {
        String valeur = Web.v(f, cle);
        if (valeur.isEmpty()) throw new IllegalArgumentException(nom + " est obligatoire.");
        return valeur;
    }

    // ==================================================================
    // CONNEXION
    // ==================================================================
    public void loginForm(HttpExchange ex) throws IOException {
        Web.html(ex, Web.pageLogin(Web.query(ex).get("err")));
    }

    public void loginPost(HttpExchange ex) throws Exception {
        Map<String, String> f = Web.form(ex);
        Admin a = s.connecter(Web.v(f, "username"), f.getOrDefault("password", ""));
        if (a == null) {
            Eleve el = s.connecterEleve(Web.v(f, "username"), f.getOrDefault("password", ""));
            if (el != null) {
                Web.ouvrirSessionEleve(ex, el.getId());
                Web.redirect(ex, "/e/accueil");
                return;
            }
            Web.redirect(ex, "/login?err=" + URLEncoder.encode("Nom d'utilisateur ou mot de passe incorrect.",
                    StandardCharsets.UTF_8));
            return;
        }
        Web.ouvrirSession(ex, a);
        Web.redirect(ex, "/dashboard");
    }

    public void logout(HttpExchange ex) throws IOException {
        Web.fermerSession(ex);
        Web.redirect(ex, "/login");
    }

    // ==================================================================
    // TABLEAU DE BORD (Accueil)
    // ==================================================================
    private static final String[] MOIS = { "Jan.", "Fév.", "Mars", "Avr.", "Mai", "Juin", "Juil.", "Août", "Sept.", "Oct.",
            "Nov.", "Déc." };

    private static String dateCourte(LocalDate d) {
        return d.getDayOfMonth() + " " + MOIS[d.getMonthValue() - 1] + " " + d.getYear();
    }

    private static String ilYa(long quand) {
        long sec = Math.max(0, (System.currentTimeMillis() - quand) / 1000);
        if (sec < 60) return "À l'instant";
        if (sec < 3600) return "Il y a " + sec / 60 + " min";
        if (sec < 86400) return "Il y a " + sec / 3600 + " h";
        return "Il y a " + sec / 86400 + " j";
    }

    /** Petite courbe décorative sous chaque chiffre clé. */
    private static String courbe(String couleur) {
        return "<svg class=\"courbe\" viewBox=\"0 0 120 34\" preserveAspectRatio=\"none\" aria-hidden=\"true\">"
                + "<path d=\"M0 26C14 28 22 12 38 16s24 14 40 6 24-16 42-10\" fill=\"none\" stroke=\"" + couleur
                + "\" stroke-width=\"2.2\" stroke-linecap=\"round\"/></svg>";
    }

    static String stat(String classe, String icone, String valeur, String libelle, int evolution,
            String lien, String couleur) {
        String signe = evolution >= 0 ? "▲ +" : "▼ ";
        return "<a class=\"stat " + classe + "\" href=\"" + lien + "\"><span class=\"puce\">" + Web.icone(icone)
                + "</span><span class=\"valeur\">" + esc(valeur) + "</span><span class=\"libelle\">" + esc(libelle)
                + "</span><span class=\"evol " + (evolution < 0 ? "bas" : "haut") + "\">" + signe + evolution
                + "%</span>" + courbe(couleur) + "</a>\n";
    }

    private static final String ASSIETTE = "<svg class=\"assiette\" viewBox=\"0 0 240 160\" role=\"img\" aria-label=\"Assiette\">"
            + "<defs><radialGradient id=\"pl\" cx=\".5\" cy=\".4\" r=\".7\"><stop offset=\"0\" stop-color=\"#ffffff\"/>"
            + "<stop offset=\"1\" stop-color=\"#d9d9ee\"/></radialGradient>"
            + "<linearGradient id=\"po\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\"><stop offset=\"0\" stop-color=\"#e08a3c\"/>"
            + "<stop offset=\"1\" stop-color=\"#9a4a1c\"/></linearGradient></defs>"
            + "<rect width=\"240\" height=\"160\" fill=\"#3b2f72\"/>"
            + "<ellipse cx=\"120\" cy=\"88\" rx=\"108\" ry=\"62\" fill=\"url(#pl)\"/>"
            + "<ellipse cx=\"120\" cy=\"88\" rx=\"84\" ry=\"46\" fill=\"#f3f3fb\"/>"
            + "<g fill=\"#fffdf6\" stroke=\"#e6e0cf\"><ellipse cx=\"78\" cy=\"78\" rx=\"34\" ry=\"24\"/>"
            + "<circle cx=\"64\" cy=\"68\" r=\"7\"/><circle cx=\"80\" cy=\"62\" r=\"7\"/><circle cx=\"92\" cy=\"72\" r=\"7\"/>"
            + "<circle cx=\"70\" cy=\"82\" r=\"7\"/><circle cx=\"88\" cy=\"86\" r=\"7\"/></g>"
            + "<path d=\"M112 96c4-22 30-30 56-22 22 7 24 28 6 36-20 8-46 6-62-14z\" fill=\"url(#po)\"/>"
            + "<path d=\"M126 92l30 10M130 82l34 12M142 76l28 10\" stroke=\"#6d300f\" stroke-width=\"3\" stroke-linecap=\"round\"/>"
            + "<g><circle cx=\"150\" cy=\"58\" r=\"8\" fill=\"#5fae45\"/><circle cx=\"164\" cy=\"54\" r=\"7\" fill=\"#7bc65a\"/>"
            + "<circle cx=\"176\" cy=\"60\" r=\"6\" fill=\"#f1a02e\"/><circle cx=\"134\" cy=\"56\" r=\"6\" fill=\"#e5483b\"/>"
            + "<circle cx=\"186\" cy=\"72\" r=\"6\" fill=\"#f4d03f\"/></g></svg>";

    public void dashboard(HttpExchange ex, Admin a) throws Exception {
        LocalDate auj = LocalDate.now();
        String mois = auj.toString().substring(0, 7);
        String moisPrec = auj.minusMonths(1).toString().substring(0, 7);
        int nbEleves = s.nombreEleves();
        int nbMenus = s.nombreMenus();

        StringBuilder h = new StringBuilder();
        h.append("<section class=\"hero\">\n<div class=\"hero-cloche\">")
                .append("<svg viewBox=\"0 0 140 110\" aria-hidden=\"true\"><defs><linearGradient id=\"cl\" x1=\"0\" y1=\"0\" x2=\"0\" y2=\"1\">"
                        + "<stop offset=\"0\" stop-color=\"#d8d9f2\"/><stop offset=\"1\" stop-color=\"#6f6fb0\"/></linearGradient></defs>"
                        + "<path d=\"M20 84a50 50 0 0 1 100 0z\" fill=\"url(#cl)\"/><rect x=\"10\" y=\"84\" width=\"120\" height=\"9\" rx=\"4.500\" fill=\"#b9bbe3\"/>"
                        + "<circle cx=\"70\" cy=\"28\" r=\"7\" fill=\"#cfd0ee\"/><path d=\"M42 60a30 30 0 0 1 22-22\" stroke=\"#fff\" stroke-width=\"4\" "
                        + "stroke-linecap=\"round\" fill=\"none\" opacity=\".7\"/><ellipse cx=\"70\" cy=\"100\" rx=\"64\" ry=\"7\" fill=\"none\" "
                        + "stroke=\"#a78bfa\" stroke-width=\"2.500\"/></svg></div>\n")
                .append("<div class=\"hero-texte\"><p class=\"bienvenue\">Bienvenue sur</p>"
                        + "<h1>Cantine <b>Scolaire</b></h1><p class=\"accroche\">Une gestion simple et efficace de votre cantine !</p></div>\n")
                .append("<p class=\"bon-appetit\">Bon appétit !</p>\n</section>\n");

        h.append("<div class=\"stats\">\n")
                .append(stat("bleu", "users", String.valueOf(nbEleves), "Élèves inscrits",
                        CantineService.evolution(nbEleves, nbEleves - s.nouveaux30Jours("eleves")), "/eleves", "#4aa8ff"))
                .append(stat("violet", "cloche", String.valueOf(nbMenus), "Menus disponibles",
                        CantineService.evolution(nbMenus, nbMenus - s.nouveaux30Jours("menus")), "/menus", "#c26bff"))
                .append(stat("vert", "carte", Web.ar(s.recettesDuMois(mois)), "Recettes ce mois",
                        CantineService.evolution(s.recettesDuMois(mois), s.recettesDuMois(moisPrec)), "/paiements", "#37d67a"))
                .append(stat("orange", "coche", String.valueOf(s.repasServisDuMois(mois)), "Repas servis ce mois",
                        CantineService.evolution(s.repasServisDuMois(mois), s.repasServisDuMois(moisPrec)), "/repas", "#ffb02e"))
                .append("</div>\n");

        // Menu du jour
        List<Menu> duJour = s.rechercherMenuParDate(Date.valueOf(auj));
        duJour.sort(java.util.Comparator.comparingInt(m -> java.util.Arrays.asList(Menu.TYPES).indexOf(m.getTypeRepas())));
        h.append("<div class=\"duo\">\n<section class=\"carte menu-jour\">\n<div class=\"carte-tete\"><h2><span class=\"puce petite\">")
                .append(Web.icone("calendrier")).append("</span>Menu du jour</h2><span class=\"pilule\">")
                .append(Web.icone("calendrier")).append(dateCourte(auj)).append("</span></div>\n");
        if (duJour.isEmpty()) {
            h.append("<p class=\"vide\">Aucun menu n'est prévu aujourd'hui.</p>\n<p><a class=\"bouton\" href=\"/menus\">Créer un menu</a></p>\n");
        } else {
            h.append("<div class=\"menu-jour-corps\">").append(ASSIETTE).append("<ul class=\"plats\">");
            for (Menu m : duJour) {
                h.append("<li>").append(m.getImage().isEmpty() ? "<span class=\"coche\">" + Web.icone("coche") + "</span>"
                                : Web.photo(m, "mini")).append("<span><small>")
                        .append(esc(Web.libelle(m.getTypeRepas()))).append(" • Déjeuner</small>").append(esc(m.getDescription()))
                        .append("</span></li>");
            }
            h.append("</ul></div>\n");
        }
        h.append("</section>\n");

        // Activité récente
        h.append("<section class=\"carte activite\">\n<div class=\"carte-tete\"><h2><span class=\"puce petite\">")
                .append(Web.icone("graphique")).append("</span>Activité récente</h2>"
                        + "<a class=\"pilule lien-pilule\" href=\"/rapports\">Voir plus ").append(Web.icone("fleche"))
                .append("</a></div>\n");
        List<CantineService.Activite> acts = s.activiteRecente(3);
        if (acts.isEmpty()) {
            h.append("<p class=\"vide\">Aucune activité pour le moment.</p>\n");
        } else {
            h.append("<ol class=\"chrono\">");
            for (CantineService.Activite ac : acts) {
                String icone = ac.type.equals("paiement") ? "carte" : ac.type.equals("eleve") ? "users" : "cloche";
                h.append("<li class=\"").append(ac.type).append("\"><span class=\"puce petite\">").append(Web.icone(icone))
                        .append("</span><span><b>").append(esc(ac.titre)).append("</b><small>").append(esc(ilYa(ac.quand)))
                        .append(" • ").append(esc(ac.detail)).append("</small></span></li>");
            }
            h.append("</ol>\n");
        }
        h.append("</section>\n</div>\n");
        Web.html(ex, Web.page("Accueil", "dashboard", a, Web.query(ex), h.toString()));
    }

    // ==================================================================
    // RECHERCHE GLOBALE (barre du haut)
    // ==================================================================
    public void recherche(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        String mot = Web.v(q, "q");
        StringBuilder h = new StringBuilder("<h1>Résultats de la recherche</h1>\n");
        if (mot.isEmpty()) {
            h.append("<p class=\"vide\">Saisissez un nom, une classe ou un plat dans la barre de recherche.</p>\n");
        } else {
            List<Eleve> eleves = s.rechercherEleves(mot);
            List<Menu> menus = s.rechercherMenus(mot);
            h.append("<section class=\"carte\">\n<h2>Élèves (").append(eleves.size()).append(")</h2>\n");
            if (eleves.isEmpty()) {
                h.append("<p class=\"vide\">Aucun élève trouvé pour « ").append(esc(mot)).append(" ».</p>\n");
            } else {
                h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Nom</th><th>Prénom</th><th>Classe</th>"
                        + "<th>Contact</th><th>Actions</th></tr></thead>\n<tbody>\n");
                for (Eleve e : eleves) {
                    h.append("<tr><td>").append(esc(e.getNom())).append("</td><td>").append(esc(e.getPrenom()))
                            .append("</td><td>").append(esc(e.getClasse())).append("</td><td>")
                            .append(esc(e.getContactParent())).append("</td><td class=\"actions\">"
                                    + "<a class=\"bouton small\" href=\"/eleves/edit?id=").append(e.getId())
                            .append("\">Modifier</a></td></tr>\n");
                }
                h.append("</tbody></table></div>\n");
            }
            h.append("</section>\n<section class=\"carte\">\n<h2>Menus (").append(menus.size()).append(")</h2>\n");
            if (menus.isEmpty()) {
                h.append("<p class=\"vide\">Aucun menu trouvé pour « ").append(esc(mot)).append(" ».</p>\n");
            } else {
                h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Date</th><th>Repas</th><th>Description</th>"
                        + "<th class=\"num\">Prix</th><th>Actions</th></tr></thead>\n<tbody>\n");
                for (Menu m : menus) {
                    h.append("<tr><td>").append(m.getDate()).append("</td><td><span class=\"badge info\">")
                            .append(esc(Web.libelle(m.getTypeRepas()))).append("</span></td><td>")
                            .append(esc(m.getDescription())).append("</td><td class=\"num\">").append(Web.ar(m.getPrix()))
                            .append("</td><td class=\"actions\"><a class=\"bouton small\" href=\"/menus/edit?id=")
                            .append(m.getId()).append("\">Modifier</a></td></tr>\n");
                }
                h.append("</tbody></table></div>\n");
            }
            h.append("</section>\n");
        }
        Web.html(ex, Web.page("Recherche", "", a, q, h.toString()));
    }

    // ==================================================================
    // RAPPORTS
    // ==================================================================
    public void rapports(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        List<Paiement> paiements = s.listerPaiements(null);
        List<Repas> repas = s.listerRepas(null);
        java.util.Map<String, double[]> parMois = new java.util.TreeMap<>(java.util.Comparator.reverseOrder());
        java.util.Map<String, double[]> parMode = new java.util.TreeMap<>();
        for (Paiement p : paiements) {
            double[] m = parMois.computeIfAbsent(p.getDatePaiement().toString().substring(0, 7), k -> new double[2]);
            m[0]++;
            m[1] += p.getMontant();
            double[] d = parMode.computeIfAbsent(p.getModePaiement(), k -> new double[2]);
            d[0]++;
            d[1] += p.getMontant();
        }
        java.util.Map<String, Integer> parStatut = new java.util.TreeMap<>();
        for (Repas r : repas) parStatut.merge(r.getStatut(), 1, Integer::sum);

        StringBuilder h = new StringBuilder("<h1>Rapports</h1>\n<div class=\"stats\">\n");
        h.append(stat("bleu", "users", String.valueOf(s.nombreEleves()), "Élèves inscrits", 0, "/eleves", "#4aa8ff")
                .replaceFirst("<span class=\"evol.*?</span>", "").replaceFirst("<svg class=\"courbe\".*?</svg>", ""));
        h.append(stat("vert", "carte", Web.ar(s.totalPaiements()), "Total des paiements", 0, "/paiements", "#37d67a")
                .replaceFirst("<span class=\"evol.*?</span>", "").replaceFirst("<svg class=\"courbe\".*?</svg>", ""));
        h.append(stat("orange", "coche", String.valueOf(s.nombreRepasServis()), "Repas servis", 0, "/repas", "#ffb02e")
                .replaceFirst("<span class=\"evol.*?</span>", "").replaceFirst("<svg class=\"courbe\".*?</svg>", ""));
        h.append(stat("violet", "cloche-alerte", String.valueOf(s.nombreDettes()), "Élèves en dette", 0, "/paiements", "#c26bff")
                .replaceFirst("<span class=\"evol.*?</span>", "").replaceFirst("<svg class=\"courbe\".*?</svg>", ""));
        h.append("</div>\n");

        h.append("<div class=\"duo\">\n<section class=\"carte\">\n<h2>Recettes par mois</h2>\n");
        if (parMois.isEmpty()) {
            h.append("<p class=\"vide\">Aucun paiement enregistré.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Mois</th><th class=\"num\">Paiements</th>"
                    + "<th class=\"num\">Total</th></tr></thead>\n<tbody>\n");
            for (java.util.Map.Entry<String, double[]> e : parMois.entrySet()) {
                h.append("<tr><td>").append(e.getKey()).append("</td><td class=\"num\">").append((int) e.getValue()[0])
                        .append("</td><td class=\"num\">").append(Web.ar(e.getValue()[1])).append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n<section class=\"carte\">\n<h2>Paiements par mode</h2>\n");
        if (parMode.isEmpty()) {
            h.append("<p class=\"vide\">Aucun paiement enregistré.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Mode</th><th class=\"num\">Paiements</th>"
                    + "<th class=\"num\">Total</th></tr></thead>\n<tbody>\n");
            for (java.util.Map.Entry<String, double[]> e : parMode.entrySet()) {
                h.append("<tr><td>").append(esc(e.getKey())).append("</td><td class=\"num\">").append((int) e.getValue()[0])
                        .append("</td><td class=\"num\">").append(Web.ar(e.getValue()[1])).append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n</div>\n");

        h.append("<div class=\"duo\">\n<section class=\"carte\">\n<h2>Repas par statut</h2>\n");
        if (parStatut.isEmpty()) {
            h.append("<p class=\"vide\">Aucun repas enregistré.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Statut</th><th class=\"num\">Repas</th></tr></thead>\n<tbody>\n");
            for (java.util.Map.Entry<String, Integer> e : parStatut.entrySet()) {
                h.append("<tr><td><span class=\"badge ").append(classeStatut(e.getKey())).append("\">").append(esc(e.getKey()))
                        .append("</span></td><td class=\"num\">").append(e.getValue()).append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n<section class=\"carte\">\n<h2>Élèves en dette</h2>\n");
        StringBuilder dettes = new StringBuilder();
        for (Eleve e : s.listerEleves()) {
            double solde = s.calculerSolde(e.getId());
            if (solde < 0) {
                dettes.append("<tr><td>").append(esc(e.getNom())).append(' ').append(esc(e.getPrenom())).append("</td><td>")
                        .append(esc(e.getClasse())).append("</td><td class=\"num\">").append(Web.ar(solde)).append("</td></tr>\n");
            }
        }
        if (dettes.length() == 0) {
            h.append("<p class=\"vide\">Aucun élève en dette.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Élève</th><th>Classe</th><th class=\"num\">Solde</th>"
                    + "</tr></thead>\n<tbody>\n").append(dettes).append("</tbody></table></div>\n");
        }
        h.append("</section>\n</div>\n");
        Web.html(ex, Web.page("Rapports", "rapports", a, q, h.toString()));
    }

    // ==================================================================
    // PARAMÈTRES
    // ==================================================================
    public void parametres(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        String h = "<h1>Paramètres</h1>\n<div class=\"duo\">\n<section class=\"carte\">\n<h2>Compte administrateur</h2>\n"
                + "<p class=\"aide\">Connecté en tant que <b>" + esc(a.getUsername()) + "</b>.</p>\n"
                + "<form class=\"grille\" method=\"post\" action=\"/parametres/motdepasse\">\n"
                + champ("Mot de passe actuel", "<input type=\"password\" name=\"ancien\" required autocomplete=\"current-password\">")
                + champ("Nouveau mot de passe (6 caractères minimum)",
                        "<input type=\"password\" name=\"nouveau\" minlength=\"6\" required autocomplete=\"new-password\">")
                + champ("Confirmer le nouveau mot de passe",
                        "<input type=\"password\" name=\"confirmation\" minlength=\"6\" required autocomplete=\"new-password\">")
                + "<div class=\"boutons\"><button type=\"submit\">Changer le mot de passe</button></div>\n</form>\n</section>\n"
                + "<section class=\"carte\">\n<h2>Données</h2>\n"
                + "<p class=\"aide\">Toutes les informations sont enregistrées dans le fichier <code>data/database.json</code>. "
                + "Pour faire une sauvegarde, copiez ce fichier.</p>\n"
                + "<p class=\"aide\">Un seul repas par jour (le déjeuner), avec trois menus au choix.</p>\n</section>\n</div>\n";
        Web.html(ex, Web.page("Paramètres", "parametres", a, q, h));
    }

    public void motDePasse(HttpExchange ex, Admin a) throws IOException {
        action(ex, "/parametres", () -> {
            Map<String, String> f = Web.form(ex);
            if (!f.getOrDefault("nouveau", "").equals(f.getOrDefault("confirmation", "")))
                throw new IllegalArgumentException("La confirmation ne correspond pas au nouveau mot de passe.");
            s.changerMotDePasse(a.getId(), f.getOrDefault("ancien", ""), f.getOrDefault("nouveau", ""));
            return "Mot de passe modifié.";
        });
    }

    // ==================================================================
    // ÉLÈVES
    // ==================================================================
    public void eleves(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        String mot = Web.v(q, "q");
        List<Eleve> liste = mot.isEmpty() ? s.listerEleves() : s.rechercherEleves(mot);

        StringBuilder h = new StringBuilder("<h1>Élèves</h1>\n");
        h.append("<section class=\"carte\">\n<h2>Ajouter un élève</h2>\n")
                .append(formulaireEleve("/eleves/add", null, "Ajouter")).append("</section>\n");

        h.append("<section class=\"carte\">\n<h2>Liste des élèves</h2>\n");
        h.append("<form class=\"recherche\" method=\"get\" action=\"/eleves\">"
                + "<input type=\"search\" name=\"q\" value=\"").append(esc(mot))
                .append("\" placeholder=\"Rechercher par nom, prénom ou classe\">"
                        + "<button type=\"submit\">Rechercher</button>");
        if (!mot.isEmpty()) h.append("<a class=\"lien\" href=\"/eleves\">Tout afficher</a>");
        h.append("</form>\n");

        if (liste.isEmpty()) {
            h.append("<p class=\"vide\">Aucun élève trouvé.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>ID</th><th>Nom</th><th>Prénom</th>"
                    + "<th>Classe</th><th>Contact parent / tuteur</th><th>Compte</th><th class=\"num\">Solde</th><th>Actions</th></tr></thead>\n<tbody>\n");
            for (Eleve e : liste) {
                h.append("<tr><td>").append(e.getId()).append("</td><td>").append(esc(e.getNom()))
                        .append("</td><td>").append(esc(e.getPrenom())).append("</td><td>")
                        .append(esc(e.getClasse())).append("</td><td>").append(esc(e.getContactParent()))
                        .append("</td><td>").append(e.aUnCompte() ? esc(e.getUsername()) : "<span class=\"badge neutre\">Aucun</span>")
                        .append("</td><td class=\"num\">").append(Web.ar(s.calculerSolde(e.getId())))
                        .append("</td><td class=\"actions\"><a class=\"bouton small\" href=\"/eleves/edit?id=")
                        .append(e.getId()).append("\">Modifier</a>")
                        .append(Web.boutonSupprimer("/eleves/delete", e.getId(),
                                "Supprimer cet élève ? Ses repas et ses paiements seront aussi supprimés."))
                        .append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n");
        Web.html(ex, Web.page("Élèves", "eleves", a, q, h.toString()));
    }

    public void eleveEdit(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        Eleve e = s.trouverEleve(Web.entier(Web.v(q, "id"), "Identifiant"));
        if (e == null) throw new IllegalArgumentException("Élève introuvable.");
        String h = "<h1>Modifier l'élève</h1>\n<section class=\"carte\">\n"
                + formulaireEleve("/eleves/update", e, "Enregistrer") + "</section>\n";
        Web.html(ex, Web.page("Modifier un élève", "eleves", a, q, h));
    }

    private String formulaireEleve(String action, Eleve e, String bouton) {
        return "<form class=\"grille\" method=\"post\" action=\"" + action + "\">\n"
                + (e == null ? "" : "<input type=\"hidden\" name=\"id\" value=\"" + e.getId() + "\">\n")
                + champ("Nom", "<input type=\"text\" name=\"nom\" maxlength=\"60\" required value=\""
                        + (e == null ? "" : esc(e.getNom())) + "\">")
                + champ("Prénom", "<input type=\"text\" name=\"prenom\" maxlength=\"60\" required value=\""
                        + (e == null ? "" : esc(e.getPrenom())) + "\">")
                + champ("Classe", "<input type=\"text\" name=\"classe\" maxlength=\"30\" required value=\""
                        + (e == null ? "" : esc(e.getClasse())) + "\">")
                + champ("Contact parent / tuteur", "<input type=\"text\" name=\"contact\" maxlength=\"100\" value=\""
                        + (e == null ? "" : esc(e.getContactParent())) + "\">")
                + champ("Identifiant du compte élève", "<input type=\"text\" name=\"username\" pattern=\"[A-Za-z0-9._-]{3,30}\" "
                        + (e == null ? "required" : "") + " autocomplete=\"off\" value=\"" + (e == null ? "" : esc(e.getUsername())) + "\">")
                + champ(e == null ? "Mot de passe (6 caractères minimum)" : "Nouveau mot de passe (vide = inchangé)",
                        "<input type=\"password\" name=\"password\" minlength=\"6\" " + (e == null ? "required" : "")
                                + " autocomplete=\"new-password\">")
                + "<div class=\"boutons\"><button type=\"submit\">" + bouton + "</button>"
                + (e == null ? "" : "<a class=\"bouton secondaire\" href=\"/eleves\">Annuler</a>")
                + "</div>\n</form>\n";
    }

    public void eleveAjouter(HttpExchange ex) throws IOException {
        action(ex, "/eleves", () -> {
            Map<String, String> f = Web.form(ex);
            String username = obligatoire(f, "username", "L'identifiant");
            String mdp = f.getOrDefault("password", "");
            s.verifierIdentifiant(username, -1);
            CantineService.verifierMotDePasse(mdp);
            s.ajouterEleve(new Eleve(0, obligatoire(f, "nom", "Le nom"), obligatoire(f, "prenom", "Le prénom"),
                    obligatoire(f, "classe", "La classe"), Web.v(f, "contact"), username, Admin.hacher(mdp)));
            return "Élève ajouté avec son compte.";
        });
    }

    public void eleveModifier(HttpExchange ex) throws IOException {
        action(ex, "/eleves", () -> {
            Map<String, String> f = Web.form(ex);
            int id = Web.entier(Web.v(f, "id"), "Identifiant");
            boolean ok = s.modifierEleve(new Eleve(id, obligatoire(f, "nom", "Le nom"),
                    obligatoire(f, "prenom", "Le prénom"), obligatoire(f, "classe", "La classe"),
                    Web.v(f, "contact")));
            if (!ok) throw new IllegalArgumentException("Élève introuvable.");
            String username = Web.v(f, "username");
            String mdp = f.getOrDefault("password", "");
            if (!username.isEmpty() || !mdp.isEmpty()) s.definirCompteEleve(id, username, mdp);
            return "Élève modifié.";
        });
    }

    public void eleveSupprimer(HttpExchange ex) throws IOException {
        action(ex, "/eleves", () -> {
            int id = Web.entier(Web.v(Web.form(ex), "id"), "Identifiant");
            if (!s.supprimerEleve(id)) throw new IllegalArgumentException("Élève introuvable.");
            return "Élève supprimé.";
        });
    }

    // ==================================================================
    // MENUS
    // ==================================================================
    public void menus(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        String jour = Web.v(q, "date");
        List<Menu> liste = jour.isEmpty() ? s.listerMenus()
                : s.rechercherMenuParDate(Web.date(jour, "La date"));

        StringBuilder h = new StringBuilder("<h1>Menus</h1>\n");
        h.append("<section class=\"carte\">\n<h2>Créer un menu</h2>\n"
                + "<p class=\"aide\">Un seul repas par jour : le déjeuner. Trois menus maximum par jour "
                + "(Menu 1, Menu 2, Menu 3), chacun avec sa photo et ses ingrédients.</p>\n")
                .append(formulaireMenu("/menus/add", null, "Créer")).append("</section>\n");

        h.append("<section class=\"carte\">\n<h2>Liste des menus</h2>\n");
        h.append("<form class=\"recherche\" method=\"get\" action=\"/menus\">"
                + "<label class=\"inline-label\">Date <input type=\"date\" name=\"date\" value=\"")
                .append(esc(jour)).append("\"></label><button type=\"submit\">Rechercher</button>");
        if (!jour.isEmpty()) h.append("<a class=\"lien\" href=\"/menus\">Tout afficher</a>");
        h.append("</form>\n");

        if (liste.isEmpty()) {
            h.append("<p class=\"vide\">Aucun menu trouvé.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>ID</th><th>Photo</th><th>Date</th><th>Menu</th>"
                    + "<th>Description et ingrédients</th><th class=\"num\">Prix</th><th>Actions</th></tr></thead>\n<tbody>\n");
            for (Menu m : liste) {
                h.append("<tr><td>").append(m.getId()).append("</td><td>").append(Web.photo(m, "mini")).append("</td><td>").append(m.getDate())
                        .append("</td><td><span class=\"badge info\">").append(esc(Web.libelle(m.getTypeRepas())))
                        .append("</span></td><td><b>").append(esc(m.getDescription())).append("</b>")
                        .append(Web.ingredients(m))
                        .append("</td><td class=\"num\">").append(Web.ar(m.getPrix()))
                        .append("</td><td class=\"actions\"><a class=\"bouton small\" href=\"/menus/edit?id=")
                        .append(m.getId()).append("\">Modifier</a>")
                        .append(Web.boutonSupprimer("/menus/delete", m.getId(),
                                "Supprimer ce menu ? Les repas associés seront aussi supprimés."))
                        .append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n");
        Web.html(ex, Web.page("Menus", "menus", a, q, h.toString()));
    }

    public void menuEdit(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        Menu m = s.trouverMenu(Web.entier(Web.v(q, "id"), "Identifiant"));
        if (m == null) throw new IllegalArgumentException("Menu introuvable.");
        String h = "<h1>Modifier le menu</h1>\n<section class=\"carte\">\n"
                + formulaireMenu("/menus/update", m, "Enregistrer") + "</section>\n";
        Web.html(ex, Web.page("Modifier un menu", "menus", a, q, h));
    }

    private String formulaireMenu(String action, Menu m, String bouton) {
        StringBuilder types = new StringBuilder("<select name=\"type\" required>");
        for (String t : Menu.TYPES) {
            types.append("<option value=\"").append(t).append("\"")
                    .append(m != null && t.equals(m.getTypeRepas()) ? " selected" : "")
                    .append(">").append(Web.libelle(t)).append(" (déjeuner)</option>");
        }
        types.append("</select>");

        String apercu = m != null && !m.getImage().isEmpty()
                ? "<img id=\"apercu\" class=\"photo apercu\" src=\"/img/" + esc(m.getImage()) + "\" alt=\"Photo actuelle\">"
                : "<img id=\"apercu\" class=\"photo apercu\" alt=\"\" hidden>";
        String photo = "<div class=\"champ-large\"><label>Photo du menu (JPEG, PNG... réduite automatiquement)\n"
                + "<input type=\"file\" id=\"fichier-photo\" accept=\"image/*\"></label>\n"
                + "<input type=\"hidden\" name=\"image_data\" id=\"image-data\">" + apercu
                + (m != null && !m.getImage().isEmpty()
                        ? "<label class=\"case\"><input type=\"checkbox\" name=\"retirer_image\" value=\"1\"> Retirer la photo actuelle</label>" : "")
                + "</div>\n" + SCRIPT_PHOTO;

        return "<form class=\"grille\" method=\"post\" action=\"" + action + "\">\n"
                + (m == null ? "" : "<input type=\"hidden\" name=\"id\" value=\"" + m.getId() + "\">\n")
                + champ("Date", "<input type=\"date\" name=\"date\" required value=\""
                        + (m == null ? LocalDate.now() : m.getDate()) + "\">")
                + champ("Menu", types.toString())
                + champ("Nom du plat", "<input type=\"text\" name=\"description\" maxlength=\"200\" required value=\""
                        + (m == null ? "" : esc(m.getDescription())) + "\">")
                + champ("Prix (Ar)", "<input type=\"number\" name=\"prix\" min=\"0\" step=\"0.01\" required value=\""
                        + (m == null ? "" : m.getPrix()) + "\">")
                + "<div class=\"champ-large\"><label>Ingrédients (séparés par des virgules)\n"
                + "<textarea name=\"ingredients\" rows=\"3\" maxlength=\"600\" placeholder=\"Riz, poulet, tomate, oignon, ail\">"
                + (m == null ? "" : esc(m.getIngredients())) + "</textarea></label></div>\n"
                + photo
                + "<div class=\"boutons\"><button type=\"submit\">" + bouton + "</button>"
                + (m == null ? "" : "<a class=\"bouton secondaire\" href=\"/menus\">Annuler</a>")
                + "</div>\n</form>\n";
    }

    /** Lit la photo choisie, la réduit à 900 px et la met en JPEG dans un champ caché. */
    private static final String SCRIPT_PHOTO = "<script>(function(){var f=document.getElementById('fichier-photo');"
            + "if(!f)return;f.addEventListener('change',function(){var file=f.files[0];if(!file)return;"
            + "var img=new Image();img.onload=function(){var max=900,r=Math.min(1,max/Math.max(img.width,img.height));"
            + "var c=document.createElement('canvas');c.width=Math.round(img.width*r);c.height=Math.round(img.height*r);"
            + "var x=c.getContext('2d');x.fillStyle='#fff';x.fillRect(0,0,c.width,c.height);x.drawImage(img,0,0,c.width,c.height);"
            + "var d=c.toDataURL('image/jpeg',0.82);document.getElementById('image-data').value=d;"
            + "var a=document.getElementById('apercu');a.src=d;a.hidden=false;};"
            + "img.onerror=function(){alert('Ce fichier n\\'est pas une image valide.');f.value='';};"
            + "img.src=URL.createObjectURL(file);});})();</script>";

    private Menu menuDepuisFormulaire(Map<String, String> f, int id) {
        double prix = Web.nombre(Web.v(f, "prix"), "Le prix");
        if (prix < 0) throw new IllegalArgumentException("Le prix ne peut pas être négatif.");
        return new Menu(id, Web.date(Web.v(f, "date"), "La date"), Web.v(f, "type"),
                obligatoire(f, "description", "Le nom du plat"), prix, Web.v(f, "ingredients"), "");
    }

    public void menuAjouter(HttpExchange ex) throws IOException {
        action(ex, "/menus", () -> {
            Map<String, String> f = Web.form(ex);
            Menu m = menuDepuisFormulaire(f, 0);
            String donnees = Web.v(f, "image_data");
            byte[] jpeg = donnees.isEmpty() ? null : CantineService.decoderImage(donnees);
            int id = s.ajouterMenu(m);
            if (jpeg != null) s.definirImageMenu(id, jpeg);
            return "Menu créé.";
        });
    }

    public void menuModifier(HttpExchange ex) throws IOException {
        action(ex, "/menus", () -> {
            Map<String, String> f = Web.form(ex);
            int id = Web.entier(Web.v(f, "id"), "Identifiant");
            String donnees = Web.v(f, "image_data");
            byte[] jpeg = donnees.isEmpty() ? null : CantineService.decoderImage(donnees);
            if (!s.modifierMenu(menuDepuisFormulaire(f, id))) throw new IllegalArgumentException("Menu introuvable.");
            if (jpeg != null) s.definirImageMenu(id, jpeg);
            else if ("1".equals(Web.v(f, "retirer_image"))) s.retirerImageMenu(id);
            return "Menu modifié.";
        });
    }

    public void menuSupprimer(HttpExchange ex) throws IOException {
        action(ex, "/menus", () -> {
            int id = Web.entier(Web.v(Web.form(ex), "id"), "Identifiant");
            if (!s.supprimerMenu(id)) throw new IllegalArgumentException("Menu introuvable.");
            return "Menu supprimé.";
        });
    }

    // ==================================================================
    // REPAS
    // ==================================================================
    public void repas(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        String filtre = Web.v(q, "eleve");
        Integer eleveId = filtre.isEmpty() ? null : Web.entier(filtre, "Élève");
        List<Eleve> eleves = s.listerEleves();
        List<Menu> menus = s.listerMenus();

        StringBuilder h = new StringBuilder("<h1>Repas</h1>\n");
        h.append("<section class=\"carte\">\n<h2>Enregistrer un repas</h2>\n");
        if (eleves.isEmpty() || menus.isEmpty()) {
            h.append("<p class=\"vide\">Il faut au moins un élève et un menu pour enregistrer un repas.</p>\n");
        } else {
            h.append("<form class=\"grille\" method=\"post\" action=\"/repas/add\">\n")
                    .append(champ("Élève", "<select name=\"eleve\" required>" + optionsEleves(eleves, null) + "</select>"));
            StringBuilder om = new StringBuilder();
            for (Menu m : menus) {
                om.append("<option value=\"").append(m.getId()).append("\">").append(m.getDate()).append(" - ")
                        .append(esc(Web.libelle(m.getTypeRepas()))).append(" - ").append(esc(m.getDescription()))
                        .append(" (").append(esc(Web.ar(m.getPrix()))).append(")</option>");
            }
            h.append(champ("Menu", "<select name=\"menu\" required>" + om + "</select>"))
                    .append(champ("Date du repas (vide = date du menu)", "<input type=\"date\" name=\"date\">"))
                    .append(champ("Statut", "<input type=\"text\" name=\"statut\" list=\"statuts\" maxlength=\"20\" "
                            + "required value=\"SERVI\">" + datalist("statuts", STATUTS)))
                    .append("<div class=\"boutons\"><button type=\"submit\">Enregistrer</button></div>\n</form>\n");
        }
        h.append("</section>\n");

        h.append("<section class=\"carte\">\n<h2>Historique des repas</h2>\n");
        h.append("<form class=\"recherche\" method=\"get\" action=\"/repas\">"
                + "<label class=\"inline-label\">Élève <select name=\"eleve\"><option value=\"\">Tous les élèves</option>")
                .append(optionsEleves(eleves, eleveId)).append("</select></label>"
                        + "<button type=\"submit\">Filtrer</button></form>\n");

        List<Repas> liste = s.listerRepas(eleveId);
        if (liste.isEmpty()) {
            h.append("<p class=\"vide\">Aucun repas enregistré.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>ID</th><th>Date</th><th>Élève</th>"
                    + "<th>Repas</th><th>Statut</th><th>Actions</th></tr></thead>\n<tbody>\n");
            for (Repas r : liste) {
                h.append("<tr><td>").append(r.getId()).append("</td><td>").append(r.getDateRepas())
                        .append("</td><td>").append(esc(r.getNomEleve())).append("</td><td>")
                        .append(esc(r.getDescriptionMenu())).append("</td><td><span class=\"badge ")
                        .append(classeStatut(r.getStatut())).append("\">").append(esc(r.getStatut()))
                        .append("</span></td><td class=\"actions\">")
                        .append("<form class=\"inline\" method=\"post\" action=\"/repas/statut\">"
                                + "<input type=\"hidden\" name=\"id\" value=\"").append(r.getId()).append("\">"
                                + "<input type=\"text\" name=\"statut\" list=\"statuts\" maxlength=\"20\" required "
                                + "class=\"court\" aria-label=\"Nouveau statut\" value=\"").append(esc(r.getStatut()))
                        .append("\"><button type=\"submit\" class=\"small\">Changer</button></form>")
                        .append(Web.boutonSupprimer("/repas/delete", r.getId(), "Supprimer ce repas ?"))
                        .append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n").append(datalist("statuts", STATUTS));
        }
        h.append("</section>\n");
        Web.html(ex, Web.page("Repas", "repas", a, q, h.toString()));
    }

    public void repasAjouter(HttpExchange ex) throws IOException {
        action(ex, "/repas", () -> {
            Map<String, String> f = Web.form(ex);
            int eleveId = Web.entier(Web.v(f, "eleve"), "Élève");
            int menuId = Web.entier(Web.v(f, "menu"), "Menu");
            if (s.trouverEleve(eleveId) == null) throw new IllegalArgumentException("Élève introuvable.");
            Menu m = s.trouverMenu(menuId);
            if (m == null) throw new IllegalArgumentException("Menu introuvable.");
            String jour = Web.v(f, "date");
            Date date = jour.isEmpty() ? m.getDate() : Web.date(jour, "La date");
            s.ajouterRepas(eleveId, menuId, date, statutValide(f));
            return "Repas enregistré.";
        });
    }

    public void repasStatut(HttpExchange ex) throws IOException {
        action(ex, "/repas", () -> {
            Map<String, String> f = Web.form(ex);
            int id = Web.entier(Web.v(f, "id"), "Identifiant");
            if (!s.modifierStatutRepas(id, statutValide(f))) throw new IllegalArgumentException("Repas introuvable.");
            return "Statut modifié.";
        });
    }

    public void repasSupprimer(HttpExchange ex) throws IOException {
        action(ex, "/repas", () -> {
            int id = Web.entier(Web.v(Web.form(ex), "id"), "Identifiant");
            if (!s.supprimerRepas(id)) throw new IllegalArgumentException("Repas introuvable.");
            return "Repas supprimé.";
        });
    }

    private static String statutValide(Map<String, String> f) {
        String statut = Web.v(f, "statut").toUpperCase();
        if (statut.isEmpty() || statut.length() > 20) {
            throw new IllegalArgumentException("Le statut est obligatoire (20 caractères maximum).");
        }
        return statut;
    }

    private static String classeStatut(String statut) {
        if ("SERVI".equals(statut)) return "ok";
        if ("RESERVE".equals(statut)) return "info";
        if ("ANNULE".equals(statut) || "ABSENT".equals(statut)) return "ko";
        return "neutre";
    }

    // ==================================================================
    // PAIEMENTS
    // ==================================================================
    public void paiements(HttpExchange ex, Admin a) throws Exception {
        Map<String, String> q = Web.query(ex);
        String filtre = Web.v(q, "eleve");
        Integer eleveId = filtre.isEmpty() ? null : Web.entier(filtre, "Élève");
        List<Eleve> eleves = s.listerEleves();

        StringBuilder h = new StringBuilder("<h1>Paiements</h1>\n");
        h.append("<section class=\"carte\">\n<h2>Enregistrer un paiement</h2>\n");
        if (eleves.isEmpty()) {
            h.append("<p class=\"vide\">Ajoutez d'abord un élève.</p>\n");
        } else {
            h.append("<form class=\"grille\" method=\"post\" action=\"/paiements/add\">\n")
                    .append(champ("Élève", "<select name=\"eleve\" required>" + optionsEleves(eleves, eleveId) + "</select>"))
                    .append(champ("Montant (Ar)", "<input type=\"number\" name=\"montant\" min=\"0.01\" step=\"0.01\" required>"))
                    .append(champ("Date", "<input type=\"date\" name=\"date\" required value=\"" + LocalDate.now() + "\">"))
                    .append(champ("Mode de paiement", "<input type=\"text\" name=\"mode\" list=\"modes\" maxlength=\"30\" "
                            + "required value=\"ESPECES\">" + datalist("modes", MODES)))
                    .append("<div class=\"boutons\"><button type=\"submit\">Enregistrer</button></div>\n</form>\n");
        }
        h.append("</section>\n");

        h.append("<section class=\"carte\">\n<h2>Historique des paiements</h2>\n");
        h.append("<form class=\"recherche\" method=\"get\" action=\"/paiements\">"
                + "<label class=\"inline-label\">Élève <select name=\"eleve\"><option value=\"\">Tous les élèves</option>")
                .append(optionsEleves(eleves, eleveId)).append("</select></label>"
                        + "<button type=\"submit\">Filtrer</button></form>\n");

        List<Paiement> liste = s.listerPaiements(eleveId);
        if (liste.isEmpty()) {
            h.append("<p class=\"vide\">Aucun paiement enregistré.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>ID</th><th>Date</th><th>Élève</th>"
                    + "<th class=\"num\">Montant</th><th>Mode</th><th>Actions</th></tr></thead>\n<tbody>\n");
            for (Paiement p : liste) {
                h.append("<tr><td>").append(p.getId()).append("</td><td>").append(p.getDatePaiement())
                        .append("</td><td>").append(esc(p.getNomEleve())).append("</td><td class=\"num\">")
                        .append(Web.ar(p.getMontant())).append("</td><td>").append(esc(Web.modeLisible(p.getModePaiement())))
                        .append(p.getReference().isEmpty() ? "" : " <small class=\"aide\">" + esc(p.getReference()) + "</small>")
                        .append("</td><td class=\"actions\">")
                        .append(Web.boutonSupprimer("/paiements/delete", p.getId(), "Supprimer ce paiement ?"))
                        .append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n");

        // Soldes : total payé - total des repas servis
        h.append("<section class=\"carte\">\n<h2>Soldes des élèves</h2>\n"
                + "<p class=\"aide\">Solde = total des paiements - prix des repas commandés (réservés ou servis). "
                + "Un solde négatif signifie que l'élève doit de l'argent.</p>\n");
        if (eleves.isEmpty()) {
            h.append("<p class=\"vide\">Aucun élève.</p>\n");
        } else {
            h.append("<div class=\"table-wrap\"><table>\n<thead><tr><th>Élève</th><th>Classe</th>"
                    + "<th class=\"num\">Solde</th><th>Situation</th></tr></thead>\n<tbody>\n");
            for (Eleve e : eleves) {
                if (eleveId != null && e.getId() != eleveId) continue;
                double solde = s.calculerSolde(e.getId());
                h.append("<tr><td>").append(esc(e.getNom())).append(' ').append(esc(e.getPrenom()))
                        .append("</td><td>").append(esc(e.getClasse())).append("</td><td class=\"num\">")
                        .append(Web.ar(solde)).append("</td><td>")
                        .append(solde < 0 ? "<span class=\"badge ko\">Dette</span>"
                                : "<span class=\"badge ok\">À jour</span>")
                        .append("</td></tr>\n");
            }
            h.append("</tbody></table></div>\n");
        }
        h.append("</section>\n");
        Web.html(ex, Web.page("Paiements", "paiements", a, q, h.toString()));
    }

    public void paiementAjouter(HttpExchange ex) throws IOException {
        action(ex, "/paiements", () -> {
            Map<String, String> f = Web.form(ex);
            int eleveId = Web.entier(Web.v(f, "eleve"), "Élève");
            if (s.trouverEleve(eleveId) == null) throw new IllegalArgumentException("Élève introuvable.");
            double montant = Web.nombre(Web.v(f, "montant"), "Le montant");
            if (montant <= 0) throw new IllegalArgumentException("Le montant doit être supérieur à 0.");
            Date date = Web.date(Web.v(f, "date"), "La date");
            String mode = Web.v(f, "mode").toUpperCase();
            if (mode.isEmpty() || mode.length() > 30) {
                throw new IllegalArgumentException("Le mode de paiement est obligatoire (30 caractères maximum).");
            }
            s.ajouterPaiement(eleveId, montant, date, mode);
            return "Paiement enregistré.";
        });
    }

    public void paiementSupprimer(HttpExchange ex) throws IOException {
        action(ex, "/paiements", () -> {
            int id = Web.entier(Web.v(Web.form(ex), "id"), "Identifiant");
            if (!s.supprimerPaiement(id)) throw new IllegalArgumentException("Paiement introuvable.");
            return "Paiement supprimé.";
        });
    }

    // ==================================================================
    // Petits morceaux de HTML réutilisés
    // ==================================================================
    private static String champ(String libelle, String controle) {
        return "<label>" + esc(libelle) + "\n" + controle + "</label>\n";
    }

    private static String optionsEleves(List<Eleve> eleves, Integer choisi) {
        StringBuilder o = new StringBuilder();
        for (Eleve e : eleves) {
            o.append("<option value=\"").append(e.getId()).append("\"")
                    .append(choisi != null && choisi == e.getId() ? " selected" : "").append(">")
                    .append(esc(e.getNom())).append(' ').append(esc(e.getPrenom())).append(" (")
                    .append(esc(e.getClasse())).append(")</option>");
        }
        return o.toString();
    }

    private static String datalist(String id, String[] valeurs) {
        StringBuilder d = new StringBuilder("<datalist id=\"" + id + "\">");
        for (String v : valeurs) d.append("<option value=\"").append(v).append("\">");
        return d.append("</datalist>").toString();
    }
}
