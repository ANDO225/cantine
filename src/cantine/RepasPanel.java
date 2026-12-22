package cantine;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.Date;
import java.sql.SQLException;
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

/** Gestion des repas : enregistrer, consulter l'historique (par élève ou complet), changer le statut. */
public class RepasPanel extends JPanel {
    private static final String TOUS = "Tous les élèves";

    private final CantineService service;
    private final DefaultTableModel modele = Ui.modele("ID", "Date", "Élève", "Menu", "Statut");
    private final JTable table = new JTable(modele);
    private final JComboBox<Object> filtre = new JComboBox<>();
    private boolean chargement = false;

    public RepasPanel(CantineService service) {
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
        bas.add(Ui.bouton("Enregistrer un repas", this, this::ajouter));
        bas.add(Ui.bouton("Changer le statut", this, this::changerStatut));
        bas.add(Ui.bouton("Supprimer", this, this::supprimer));
        add(bas, BorderLayout.SOUTH);

        rafraichir();
    }

    /** Recharge la liste des élèves du filtre puis le tableau. */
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
            for (Repas r : service.listerRepas(id)) {
                modele.addRow(new Object[] { r.getId(), r.getDateRepas().toString(), r.getNomEleve(),
                        r.getDescriptionMenu(), r.getStatut() });
            }
        } catch (SQLException ex) {
            Ui.erreur(this, ex);
        }
    }

    private static JComboBox<String> comboStatut(String valeur) {
        JComboBox<String> c = new JComboBox<>(new String[] { "SERVI", "RESERVE", "ANNULE", "ABSENT" });
        c.setEditable(true); // on peut aussi taper un autre statut
        c.setSelectedItem(valeur);
        return c;
    }

    private String lireStatut(JComboBox<String> c) {
        Object v = c.getEditor().getItem();
        String s = v == null ? "" : v.toString().trim().toUpperCase();
        if (s.isEmpty() || s.length() > 20) {
            Ui.info(this, "Statut invalide (1 à 20 caractères).");
            return null;
        }
        return s;
    }

    private void ajouter() throws SQLException {
        List<Eleve> eleves = service.listerEleves();
        List<Menu> menus = service.listerMenus();
        if (eleves.isEmpty() || menus.isEmpty()) {
            Ui.info(this, "Il faut au moins un élève et un menu avant d'enregistrer un repas.");
            return;
        }

        JComboBox<Eleve> cbEleve = new JComboBox<>(eleves.toArray(new Eleve[0]));
        JComboBox<Menu> cbMenu = new JComboBox<>(menus.toArray(new Menu[0]));
        JTextField date = new JTextField(menus.get(0).getDate().toString(), 12);
        JComboBox<String> cbStatut = comboStatut("SERVI");
        cbMenu.addActionListener(e -> {
            Menu m = (Menu) cbMenu.getSelectedItem();
            if (m != null) date.setText(m.getDate().toString());
        });

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("Élève :"));
        p.add(cbEleve);
        p.add(new JLabel("Menu :"));
        p.add(cbMenu);
        p.add(new JLabel("Date du repas (aaaa-mm-jj) :"));
        p.add(date);
        p.add(new JLabel("Statut :"));
        p.add(cbStatut);

        int choix = JOptionPane.showConfirmDialog(this, p, "Enregistrer un repas",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return;

        String statut = lireStatut(cbStatut);
        if (statut == null) return;
        Date d;
        try {
            d = Date.valueOf(date.getText().trim());
        } catch (IllegalArgumentException ex) {
            Ui.info(this, "Date invalide : utilisez le format aaaa-mm-jj.");
            return;
        }
        service.ajouterRepas(((Eleve) cbEleve.getSelectedItem()).getId(),
                ((Menu) cbMenu.getSelectedItem()).getId(), d, statut);
        rafraichir();
    }

    private void changerStatut() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un repas");
        if (id == null) return;
        String actuel = String.valueOf(modele.getValueAt(table.convertRowIndexToModel(table.getSelectedRow()), 4));
        JComboBox<String> cb = comboStatut(actuel);
        int choix = JOptionPane.showConfirmDialog(this, cb, "Nouveau statut du repas",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return;
        String statut = lireStatut(cb);
        if (statut == null) return;
        service.modifierStatutRepas(id, statut);
        remplir();
    }

    private void supprimer() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un repas");
        if (id == null) return;
        if (Ui.confirmer(this, "Supprimer ce repas ?")) {
            service.supprimerRepas(id);
            remplir();
        }
    }
}
