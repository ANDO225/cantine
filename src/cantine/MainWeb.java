package cantine;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Version web de CantineManager : serveur HTTP intégré au JDK (sans Servlets ni Tomcat).
 * Lancer cette classe puis ouvrir http://localhost:8080 dans le navigateur.
 */
public class MainWeb {
    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));

    public static void main(String[] args) {
        try {
            Database.initialiser();
        } catch (Exception e) {
            System.out.println("Impossible de lire la base de données JSON : " + e.getMessage());
            return;
        }
        try {
            demarrer(new CantineService(), PORT);
        } catch (IOException e) {
            System.out.println("Impossible de démarrer le serveur (le port " + PORT + " est peut-être déjà utilisé) : "
                    + e.getMessage());
        }
    }

    /** Démarre le serveur ; il n'écoute que sur cet ordinateur (localhost). */
    public static HttpServer demarrer(CantineService service, int port) throws IOException {
        Pages pages = new Pages(service);
        PagesEleve pagesEleve = new PagesEleve(service);
        HttpServer serveur = HttpServer.create(new InetSocketAddress(System.getenv("HOST") != null ? InetAddress.getByName(System.getenv("HOST")) : InetAddress.getLoopbackAddress(), port), 0);
        serveur.createContext("/", ex -> traiter(ex, service, pages, pagesEleve));
        serveur.setExecutor(null);
        serveur.start();
        System.out.println("CantineManager démarré : http://localhost:" + port);
        System.out.println("Compte par défaut : admin / admin123");
        return serveur;
    }

    private static void traiter(HttpExchange ex, CantineService service, Pages pages, PagesEleve pagesEleve) {
        String chemin = ex.getRequestURI().getPath();
        try {
            route(ex, service, pages, pagesEleve, chemin);
        } catch (IllegalArgumentException e) {
            // Donnée invalide dans l'adresse : retour à la page principale de la section avec un message
            try {
                Web.retour(ex, racine(chemin), false, e.getMessage());
            } catch (Exception ignore) {
                // réponse déjà envoyée
            }
        } catch (Exception e) {
            e.printStackTrace();
            try {
                Web.envoyer(ex, 500, "text/html; charset=UTF-8",
                        ("<!DOCTYPE html><meta charset=\"UTF-8\"><link rel=\"stylesheet\" href=\"/style.css\">"
                                + "<main><h1>Erreur</h1><p class=\"flash err\">" + Web.esc(e.getMessage())
                                + "</p><p><a href=\"/dashboard\">Retour au tableau de bord</a></p></main>")
                                .getBytes("UTF-8"));
            } catch (Exception ignore) {
                // réponse déjà envoyée
            }
        } finally {
            ex.close();
        }
    }

    /** "/eleves/edit" -> "/eleves" */
    private static String racine(String chemin) {
        if (chemin.startsWith("/e/")) return "/e/accueil";
        int i = chemin.indexOf('/', 1);
        return i < 0 ? chemin : chemin.substring(0, i);
    }

    private static void route(HttpExchange ex, CantineService service, Pages pages, PagesEleve pagesEleve, String chemin) throws Exception {
        String methode = ex.getRequestMethod();

        if (chemin.equals("/style.css")) {
            ex.getResponseHeaders().set("Cache-Control", "no-cache");
            Web.envoyer(ex, 200, "text/css; charset=UTF-8", lireCss());
            return;
        }
        Integer eid = Web.eleveId(ex);
        Eleve eleve = eid == null ? null : service.trouverEleve(eid);

        if (chemin.equals("/")) {
            Web.redirect(ex, Web.admin(ex) != null ? "/dashboard" : eleve != null ? "/e/accueil" : "/login");
            return;
        }
        if (chemin.equals("/login")) {
            if (methode.equals("POST")) pages.loginPost(ex);
            else pages.loginForm(ex);
            return;
        }
        if (chemin.equals("/inscription")) {
            if (methode.equals("POST")) pagesEleve.inscriptionPost(ex);
            else pagesEleve.inscriptionForm(ex);
            return;
        }
        if (chemin.equals("/logout")) {
            pages.logout(ex);
            return;
        }

        // Photos des menus : visibles par l'administrateur et par les élèves connectés
        if (chemin.startsWith("/img/")) {
            if (Web.admin(ex) == null && eleve == null) {
                Web.redirect(ex, "/login");
                return;
            }
            byte[] image = service.lireImage(chemin.substring(5));
            if (image == null) {
                Web.envoyer(ex, 404, "text/plain; charset=UTF-8", "Image introuvable".getBytes("UTF-8"));
            } else {
                ex.getResponseHeaders().set("Cache-Control", "private, max-age=86400");
                Web.envoyer(ex, 200, "image/jpeg", image);
            }
            return;
        }

        // Espace élève
        if (chemin.startsWith("/e/")) {
            if (eleve == null) {
                Web.redirect(ex, Web.admin(ex) != null ? "/dashboard" : "/login");
                return;
            }
            switch (methode + " " + chemin) {
                case "GET /e/accueil": pagesEleve.accueil(ex, eleve); break;
                case "GET /e/menus": pagesEleve.menus(ex, eleve); break;
                case "POST /e/commander": pagesEleve.commander(ex, eleve); break;
                case "POST /e/annuler": pagesEleve.annuler(ex, eleve); break;
                case "GET /e/commandes": pagesEleve.commandes(ex, eleve); break;
                case "GET /e/paiements": pagesEleve.paiements(ex, eleve); break;
                case "POST /e/payer": pagesEleve.payer(ex, eleve); break;
                case "GET /e/profil": pagesEleve.profil(ex, eleve); break;
                case "POST /e/profil/motdepasse": pagesEleve.motDePasse(ex, eleve); break;
                default:
                    Web.envoyer(ex, 404, "text/html; charset=UTF-8",
                            ("<!DOCTYPE html><meta charset=\"UTF-8\"><link rel=\"stylesheet\" href=\"/style.css\">"
                                    + "<main><h1>Page introuvable</h1><p><a href=\"/e/accueil\">Retour à l'accueil</a></p></main>")
                                    .getBytes("UTF-8"));
            }
            return;
        }

        // Toutes les autres pages sont réservées à l'administrateur connecté
        Admin admin = Web.admin(ex);
        if (admin == null) {
            Web.redirect(ex, eleve != null ? "/e/accueil" : "/login");
            return;
        }

        switch (methode + " " + chemin) {
            case "GET /dashboard": pages.dashboard(ex, admin); break;

            case "GET /recherche": pages.recherche(ex, admin); break;
            case "GET /rapports": pages.rapports(ex, admin); break;
            case "GET /parametres": pages.parametres(ex, admin); break;
            case "POST /parametres/motdepasse": pages.motDePasse(ex, admin); break;

            case "GET /eleves": pages.eleves(ex, admin); break;
            case "GET /eleves/edit": pages.eleveEdit(ex, admin); break;
            case "POST /eleves/add": pages.eleveAjouter(ex); break;
            case "POST /eleves/update": pages.eleveModifier(ex); break;
            case "POST /eleves/delete": pages.eleveSupprimer(ex); break;

            case "GET /menus": pages.menus(ex, admin); break;
            case "GET /menus/edit": pages.menuEdit(ex, admin); break;
            case "POST /menus/add": pages.menuAjouter(ex); break;
            case "POST /menus/update": pages.menuModifier(ex); break;
            case "POST /menus/delete": pages.menuSupprimer(ex); break;

            case "GET /repas": pages.repas(ex, admin); break;
            case "POST /repas/add": pages.repasAjouter(ex); break;
            case "POST /repas/statut": pages.repasStatut(ex); break;
            case "POST /repas/delete": pages.repasSupprimer(ex); break;

            case "GET /paiements": pages.paiements(ex, admin); break;
            case "POST /paiements/add": pages.paiementAjouter(ex); break;
            case "POST /paiements/delete": pages.paiementSupprimer(ex); break;

            default:
                Web.envoyer(ex, 404, "text/html; charset=UTF-8",
                        ("<!DOCTYPE html><meta charset=\"UTF-8\"><link rel=\"stylesheet\" href=\"/style.css\">"
                                + "<main><h1>Page introuvable</h1><p><a href=\"/dashboard\">Retour au tableau de bord</a></p></main>")
                                .getBytes("UTF-8"));
        }
    }

    /** Lit style.css (placé à côté des fichiers .java, dans le package cantine). */
    private static byte[] lireCss() throws IOException {
        try (InputStream in = MainWeb.class.getResourceAsStream("style.css")) {
            if (in != null) return in.readAllBytes();
        }
        return Files.readAllBytes(Path.of("src", "cantine", "style.css"));
    }
}
