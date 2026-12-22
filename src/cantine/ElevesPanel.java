package cantine;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Gestion des élèves : afficher, rechercher, ajouter, modifier, supprimer. */
public class ElevesPanel extends JPanel {
    private final CantineService service;
    private final DefaultTableModel modele = Ui.modele("ID", "Nom", "Prénom", "Classe", "Contact parent / tuteur");
    private final JTable table = new JTable(modele);
    private final JTextField champRecherche = new JTextField(20);

    public ElevesPanel(CantineService service) {
        this.service = service;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(new JLabel("Rechercher (nom, prénom ou classe) :"));
        haut.add(champRecherche);
        haut.add(Ui.bouton("Rechercher", this, this::rafraichir));
        haut.add(Ui.bouton("Tout afficher", this, () -> {
            champRecherche.setText("");
            rafraichir();
        }));
        champRecherche.addActionListener(e -> rafraichir());
        add(haut, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bas.add(Ui.bouton("Ajouter", this, this::ajouter));
        bas.add(Ui.bouton("Modifier", this, this::modifier));
        bas.add(Ui.bouton("Supprimer", this, this::supprimer));
        add(bas, BorderLayout.SOUTH);

        rafraichir();
    }

    public void rafraichir() {
        try {
            String mot = champRecherche.getText().trim();
            List<Eleve> liste = mot.isEmpty() ? service.listerEleves() : service.rechercherEleves(mot);
            modele.setRowCount(0);
            for (Eleve e : liste) {
                modele.addRow(new Object[] { e.getId(), e.getNom(), e.getPrenom(), e.getClasse(), e.getContactParent() });
            }
        } catch (SQLException ex) {
            Ui.erreur(this, ex);
        }
    }

    private void ajouter() throws SQLException {
        Eleve e = saisir(null);
        if (e != null) {
            service.ajouterEleve(e);
            rafraichir();
        }
    }

    private void modifier() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un élève");
        if (id == null) return;
        Eleve actuel = service.trouverEleve(id);
        if (actuel == null) {
            Ui.info(this, "Élève introuvable.");
            rafraichir();
            return;
        }
        Eleve e = saisir(actuel);
        if (e != null) {
            service.modifierEleve(e);
            rafraichir();
        }
    }

    private void supprimer() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un élève");
        if (id == null) return;
        if (Ui.confirmer(this, "Supprimer cet élève ?\nSes repas et ses paiements seront aussi supprimés.")) {
            service.supprimerEleve(id);
            rafraichir();
        }
    }

    /** Formulaire d'ajout (existant == null) ou de modification. Retourne null si annulé ou invalide. */
    private Eleve saisir(Eleve existant) {
        JTextField nom = new JTextField(existant == null ? "" : existant.getNom(), 18);
        JTextField prenom = new JTextField(existant == null ? "" : existant.getPrenom(), 18);
        JTextField classe = new JTextField(existant == null ? "" : existant.getClasse(), 18);
        JTextField contact = new JTextField(existant == null ? "" : existant.getContactParent(), 18);

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("Nom :"));
        p.add(nom);
        p.add(new JLabel("Prénom :"));
        p.add(prenom);
        p.add(new JLabel("Classe :"));
        p.add(classe);
        p.add(new JLabel("Contact parent / tuteur :"));
        p.add(contact);

        int choix = JOptionPane.showConfirmDialog(this, p,
                existant == null ? "Nouvel élève" : "Modifier l'élève",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return null;

        if (nom.getText().trim().isEmpty() || prenom.getText().trim().isEmpty()
                || classe.getText().trim().isEmpty()) {
            Ui.info(this, "Le nom, le prénom et la classe sont obligatoires.");
            return null;
        }
        return new Eleve(existant == null ? 0 : existant.getId(), nom.getText().trim(),
                prenom.getText().trim(), classe.getText().trim(), contact.getText().trim());
    }
}
