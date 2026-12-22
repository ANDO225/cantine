package cantine;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** Gestion des paiements : enregistrer, historique, solde d'un élève, supprimer. */
public class PaiementsPanel extends JPanel {
    private static final String TOUS = "Tous les élèves";

    private final CantineService service;
    private final DefaultTableModel modele = Ui.modele("ID", "Date", "Élève", "Montant (Ar)", "Mode");
    private final JTable table = new JTable(modele);
    private final JComboBox<Object> filtre = new JComboBox<>();
    private boolean chargement = false;

    public PaiementsPanel(CantineService service) {
        this.service = service;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(new JLabel("Historique de :"));
        haut.add(filtre);
        filtre.addActionListener(e -> {
            if (!chargement) remplir();
        });
        add(haut, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bas.add(Ui.bouton("Enregistrer un paiement", this, this::ajouter));
        bas.add(Ui.bouton("Solde d'un élève", this, this::solde));
        bas.add(Ui.bouton("Supprimer", this, this::supprimer));
        add(bas, BorderLayout.SOUTH);

        rafraichir();
    }

    public void rafraichir() {
        try {
            Object choix = filtre.getSelectedItem();
            Integer idChoisi = choix instanceof Eleve ? ((Eleve) choix).getId() : null;
            chargement = true;
            filtre.removeAllItems();
            filtre.addItem(TOUS);
            Object aSelectionner = TOUS;
            for (Eleve e : service.listerEleves()) {
                filtre.addItem(e);
                if (idChoisi != null && e.getId() == idChoisi) aSelectionner = e;
            }
            filtre.setSelectedItem(aSelectionner);
        } catch (SQLException ex) {
            Ui.erreur(this, ex);
        } finally {
            chargement = false;
        }
        remplir();
    }

    private void remplir() {
        try {
            Object choix = filtre.getSelectedItem();
            Integer id = choix instanceof Eleve ? ((Eleve) choix).getId() : null;
            modele.setRowCount(0);
            for (Paiement p : service.listerPaiements(id)) {
                modele.addRow(new Object[] { p.getId(), p.getDatePaiement().toString(), p.getNomEleve(),
                        String.format("%.2f", p.getMontant()), p.getModePaiement() });
            }
        } catch (SQLException ex) {
            Ui.erreur(this, ex);
        }
    }

    private void ajouter() throws SQLException {
        List<Eleve> eleves = service.listerEleves();
        if (eleves.isEmpty()) {
            Ui.info(this, "Ajoutez d'abord un élève avant d'enregistrer un paiement.");
            return;
        }

        JComboBox<Eleve> cbEleve = new JComboBox<>(eleves.toArray(new Eleve[0]));
        JTextField montant = new JTextField(12);
        JTextField date = new JTextField(LocalDate.now().toString(), 12);
        JComboBox<String> cbMode = new JComboBox<>(new String[] { "ESPECES", "MOBILE_MONEY", "VIREMENT" });
        cbMode.setEditable(true);

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("Élève :"));
        p.add(cbEleve);
        p.add(new JLabel("Montant (Ar) :"));
        p.add(montant);
        p.add(new JLabel("Date (aaaa-mm-jj) :"));
        p.add(date);
        p.add(new JLabel("Mode de paiement :"));
        p.add(cbMode);

        int choix = JOptionPane.showConfirmDialog(this, p, "Enregistrer un paiement",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return;

        try {
            double valeur = Double.parseDouble(montant.getText().trim().replace(',', '.'));
            Date d = Date.valueOf(date.getText().trim());
            Object m = cbMode.getEditor().getItem();
            String mode = m == null ? "" : m.toString().trim().toUpperCase();
            if (valeur <= 0 || mode.isEmpty() || mode.length() > 30) throw new IllegalArgumentException();
            service.ajouterPaiement(((Eleve) cbEleve.getSelectedItem()).getId(), valeur, d, mode);
            rafraichir();
        } catch (IllegalArgumentException ex) {
            Ui.info(this, "Données invalides : montant positif, date au format aaaa-mm-jj et mode obligatoires.");
        }
    }

    private void solde() throws SQLException {
        List<Eleve> eleves = service.listerEleves();
        if (eleves.isEmpty()) {
            Ui.info(this, "Aucun élève enregistré.");
            return;
        }
        JComboBox<Eleve> cb = new JComboBox<>(eleves.toArray(new Eleve[0]));
        Object courant = filtre.getSelectedItem();
        if (courant instanceof Eleve) {
            for (Eleve e : eleves) {
                if (e.getId() == ((Eleve) courant).getId()) cb.setSelectedItem(e);
            }
        }
        int choix = JOptionPane.showConfirmDialog(this, cb, "Choisir un élève",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return;

        Eleve e = (Eleve) cb.getSelectedItem();
        double s = service.calculerSolde(e.getId());
        Ui.info(this, String.format("Solde de %s %s : %.2f Ar%n%s", e.getNom(), e.getPrenom(), s,
                s < 0 ? "L'élève doit encore de l'argent (dette)." : "Compte à jour ou en crédit."));
    }

    private void supprimer() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un paiement");
        if (id == null) return;
        if (Ui.confirmer(this, "Supprimer ce paiement ?")) {
            service.supprimerPaiement(id);
            remplir();
        }
    }
}
