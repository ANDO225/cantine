package cantine;

import java.sql.Date;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final Scanner sc = new Scanner(System.in);
    private static final CantineService service = new CantineService();

    public static void main(String[] args) {
        try {
            Database.initialiser();
        } catch (Exception e) {
            System.out.println("Impossible de se connecter à MySQL : " + e.getMessage());
            return;
        }

        System.out.println("=== CantineManager ===");
        if (!connexion()) {
            System.out.println("Trop de tentatives. Fermeture.");
            return;
        }

        boolean continuer = true;
        while (continuer) {
            System.out.println("\n===== MENU PRINCIPAL =====");
            System.out.println("1. Tableau de bord");
            System.out.println("2. Gestion des élèves");
            System.out.println("3. Gestion des menus");
            System.out.println("4. Gestion des repas");
            System.out.println("5. Gestion des paiements");
            System.out.println("0. Déconnexion");
            int choix = lireEntier("Votre choix : ");
            try {
                switch (choix) {
                    case 1: service.afficherTableauDeBord(); break;
                    case 2: menuEleves(); break;
                    case 3: menuMenus(); break;
                    case 4: menuRepas(); break;
                    case 5: menuPaiements(); break;
                    case 0: continuer = false; System.out.println("Déconnecté. Au revoir !"); break;
                    default: System.out.println("Choix invalide.");
                }
            } catch (Exception e) {
                System.out.println("Erreur : " + e.getMessage());
            }
        }
    }

    // ---------- Connexion ----------
    private static boolean connexion() {
        for (int essai = 1; essai <= 3; essai++) {
            String user = lireTexte("Nom d'utilisateur : ");
            String mdp = lireTexte("Mot de passe : ");
            try {
                Admin a = service.connecter(user, mdp);
                if (a != null) {
                    System.out.println("Bienvenue, " + a.getUsername() + " !");
                    return true;
                }
            } catch (Exception e) {
                System.out.println("Erreur : " + e.getMessage());
            }
            System.out.println("Identifiants incorrects (" + essai + "/3).");
        }
        return false;
    }

    // ---------- Élèves ----------
    private static void menuEleves() throws Exception {
        System.out.println("\n--- ÉLÈVES ---");
        System.out.println("1. Ajouter  2. Afficher  3. Rechercher  4. Modifier  5. Supprimer  0. Retour");
        switch (lireEntier("Choix : ")) {
            case 1:
                service.ajouterEleve(new Eleve(0, lireTexte("Nom : "), lireTexte("Prénom : "),
                        lireTexte("Classe : "), lireTexte("Contact parent/tuteur : ")));
                System.out.println("Élève ajouté.");
                break;
            case 2:
                afficher(service.listerEleves());
                break;
            case 3:
                afficher(service.rechercherEleves(lireTexte("Nom, prénom ou classe : ")));
                break;
            case 4:
                int id = lireEntier("ID de l'élève : ");
                if (service.trouverEleve(id) == null) { System.out.println("Introuvable."); break; }
                boolean ok = service.modifierEleve(new Eleve(id, lireTexte("Nouveau nom : "),
                        lireTexte("Nouveau prénom : "), lireTexte("Nouvelle classe : "),
                        lireTexte("Nouveau contact : ")));
                System.out.println(ok ? "Élève modifié." : "Échec.");
                break;
            case 5:
                System.out.println(service.supprimerEleve(lireEntier("ID à supprimer : "))
                        ? "Élève supprimé (ses repas et paiements aussi)." : "Introuvable.");
                break;
            default: break;
        }
    }

    // ---------- Menus ----------
    private static void menuMenus() throws Exception {
        System.out.println("\n--- MENUS ---");
        System.out.println("1. Créer  2. Afficher  3. Rechercher par date  4. Modifier  5. Supprimer  0. Retour");
        switch (lireEntier("Choix : ")) {
            case 1:
                service.ajouterMenu(new Menu(0, lireDate("Date (aaaa-mm-jj) : "), lireTypeRepas(),
                        lireTexte("Description : "), lireDouble("Prix (Ar) : ")));
                System.out.println("Menu créé.");
                break;
            case 2:
                afficher(service.listerMenus());
                break;
            case 3:
                afficher(service.rechercherMenuParDate(lireDate("Date (aaaa-mm-jj) : ")));
                break;
            case 4:
                int id = lireEntier("ID du menu : ");
                boolean ok = service.modifierMenu(new Menu(id, lireDate("Nouvelle date : "), lireTypeRepas(),
                        lireTexte("Nouvelle description : "), lireDouble("Nouveau prix : ")));
                System.out.println(ok ? "Menu modifié." : "Introuvable.");
                break;
            case 5:
                System.out.println(service.supprimerMenu(lireEntier("ID à supprimer : "))
                        ? "Menu supprimé." : "Introuvable.");
                break;
            default: break;
        }
    }

    // ---------- Repas ----------
    private static void menuRepas() throws Exception {
        System.out.println("\n--- REPAS ---");
        System.out.println("1. Enregistrer  2. Historique complet  3. Repas d'un élève  4. Changer statut  5. Supprimer  0. Retour");
        switch (lireEntier("Choix : ")) {
            case 1:
                int eleveId = lireEntier("ID de l'élève : ");
                if (service.trouverEleve(eleveId) == null) { System.out.println("Élève introuvable."); break; }
                int menuId = lireEntier("ID du menu : ");
                service.ajouterRepas(eleveId, menuId, lireDate("Date du repas (aaaa-mm-jj) : "),
                        lireStatut());
                System.out.println("Repas enregistré.");
                break;
            case 2:
                afficher(service.listerRepas(null));
                break;
            case 3:
                afficher(service.listerRepas(lireEntier("ID de l'élève : ")));
                break;
            case 4:
                System.out.println(service.modifierStatutRepas(lireEntier("ID du repas : "), lireStatut())
                        ? "Statut modifié." : "Introuvable.");
                break;
            case 5:
                System.out.println(service.supprimerRepas(lireEntier("ID à supprimer : "))
                        ? "Repas supprimé." : "Introuvable.");
                break;
            default: break;
        }
    }

    // ---------- Paiements ----------
    private static void menuPaiements() throws Exception {
        System.out.println("\n--- PAIEMENTS ---");
        System.out.println("1. Enregistrer  2. Historique complet  3. Paiements d'un élève  4. Solde d'un élève  5. Supprimer  0. Retour");
        switch (lireEntier("Choix : ")) {
            case 1:
                int eleveId = lireEntier("ID de l'élève : ");
                if (service.trouverEleve(eleveId) == null) { System.out.println("Élève introuvable."); break; }
                service.ajouterPaiement(eleveId, lireDouble("Montant (Ar) : "),
                        lireDate("Date (aaaa-mm-jj) : "),
                        lireTexte("Mode (ESPECES / MOBILE_MONEY / VIREMENT) : ").toUpperCase());
                System.out.println("Paiement enregistré.");
                break;
            case 2:
                afficher(service.listerPaiements(null));
                break;
            case 3:
                afficher(service.listerPaiements(lireEntier("ID de l'élève : ")));
                break;
            case 4:
                int id = lireEntier("ID de l'élève : ");
                Eleve e = service.trouverEleve(id);
                if (e == null) { System.out.println("Élève introuvable."); break; }
                double solde = service.calculerSolde(id);
                System.out.printf("Solde de %s %s : %.2f Ar %s%n", e.getNom(), e.getPrenom(), solde,
                        solde < 0 ? "(dette)" : "(à jour / crédit)");
                break;
            case 5:
                System.out.println(service.supprimerPaiement(lireEntier("ID à supprimer : "))
                        ? "Paiement supprimé." : "Introuvable.");
                break;
            default: break;
        }
    }

    // ---------- Utilitaires de saisie ----------
    private static <T> void afficher(List<T> liste) {
        if (liste.isEmpty()) {
            System.out.println("Aucun résultat.");
            return;
        }
        for (T t : liste) System.out.println(t);
    }

    private static String lireTexte(String message) {
        System.out.print(message);
        return sc.nextLine().trim();
    }

    private static int lireEntier(String message) {
        while (true) {
            try {
                return Integer.parseInt(lireTexte(message));
            } catch (NumberFormatException e) {
                System.out.println("Veuillez entrer un nombre entier.");
            }
        }
    }

    private static double lireDouble(String message) {
        while (true) {
            try {
                return Double.parseDouble(lireTexte(message).replace(',', '.'));
            } catch (NumberFormatException e) {
                System.out.println("Veuillez entrer un nombre valide.");
            }
        }
    }

    private static Date lireDate(String message) {
        while (true) {
            try {
                return Date.valueOf(lireTexte(message));
            } catch (IllegalArgumentException e) {
                System.out.println("Format invalide, utilisez aaaa-mm-jj.");
            }
        }
    }

    private static String lireTypeRepas() {
        while (true) {
            System.out.println("Menu du déjeuner : 1. MENU_1  2. MENU_2  3. MENU_3");
            int n = lireEntier("Numéro du menu (1-3) : ");
            if (n >= 1 && n <= Menu.TYPES.length) return Menu.TYPES[n - 1];
            System.out.println("Choisissez 1, 2 ou 3.");
        }
    }

    private static String lireStatut() {
        while (true) {
            String s = lireTexte("Statut (ex : RESERVE, SERVI, ANNULE, ABSENT... ou autre) : ").toUpperCase();
            if (!s.isEmpty() && s.length() <= 20) return s;
            System.out.println("Statut invalide (1 à 20 caractères).");
        }
    }
}
