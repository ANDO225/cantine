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

/** Gestion des menus : créer, afficher, rechercher par date, modifier, supprimer. */
public class MenusPanel extends JPanel {
    private final CantineService service;
    private final DefaultTableModel modele = Ui.modele("ID", "Date", "Repas", "Description", "Prix (Ar)");
    private final JTable table = new JTable(modele);
    private final JTextField champDate = new JTextField(10);

    public MenusPanel(CantineService service) {
        this.service = service;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(new JLabel("Rechercher par date (aaaa-mm-jj) :"));
        haut.add(champDate);
        haut.add(Ui.bouton("Rechercher", this, this::rafraichir));
        haut.add(Ui.bouton("Tout afficher", this, () -> {
            champDate.setText("");
            rafraichir();
        }));
        champDate.addActionListener(e -> rafraichir());
        add(haut, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bas.add(Ui.bouton("Créer un menu", this, this::ajouter));
        bas.add(Ui.bouton("Modifier", this, this::modifier));
        bas.add(Ui.bouton("Supprimer", this, this::supprimer));
        add(bas, BorderLayout.SOUTH);

        rafraichir();
    }

    public void rafraichir() {
        try {
            String texte = champDate.getText().trim();
            List<Menu> liste;
            if (texte.isEmpty()) {
                liste = service.listerMenus();
            } else {
                try {
                    liste = service.rechercherMenuParDate(Date.valueOf(texte));
                } catch (IllegalArgumentException ex) {
                    Ui.info(this, "Date invalide : utilisez le format aaaa-mm-jj.");
                    return;
                }
            }
            modele.setRowCount(0);
            for (Menu m : liste) {
                modele.addRow(new Object[] { m.getId(), m.getDate().toString(), m.getTypeRepas(), m.getDescription(),
                        String.format("%.2f", m.getPrix()) });
            }
        } catch (SQLException ex) {
            Ui.erreur(this, ex);
        }
    }

    private void ajouter() throws SQLException {
        Menu m = saisir(null);
        if (m != null) {
            service.ajouterMenu(m);
            rafraichir();
        }
    }

    private void modifier() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un menu");
        if (id == null) return;
        // On retrouve le menu dans la liste complète pour pré-remplir le formulaire
        Menu actuel = null;
        for (Menu m : service.listerMenus()) {
            if (m.getId() == id) actuel = m;
        }
        if (actuel == null) {
            Ui.info(this, "Menu introuvable.");
            rafraichir();
            return;
        }
        Menu m = saisir(actuel);
        if (m != null) {
            service.modifierMenu(m);
            rafraichir();
        }
    }

    private void supprimer() throws SQLException {
        Integer id = Ui.idSelectionne(this, table, modele, "un menu");
        if (id == null) return;
        if (Ui.confirmer(this, "Supprimer ce menu ?\nLes repas associés seront aussi supprimés.")) {
            service.supprimerMenu(id);
            rafraichir();
        }
    }

    private Menu saisir(Menu existant) {
        JTextField date = new JTextField(existant == null ? LocalDate.now().toString()
                : existant.getDate().toString(), 14);
        JComboBox<String> type = new JComboBox<>(Menu.TYPES);
        if (existant != null) type.setSelectedItem(existant.getTypeRepas());
        JTextField description = new JTextField(existant == null ? "" : existant.getDescription(), 24);
        JTextField prix = new JTextField(existant == null ? "" : String.valueOf(existant.getPrix()), 14);

        JPanel p = new JPanel(new GridLayout(0, 2, 6, 6));
        p.add(new JLabel("Date (aaaa-mm-jj) :"));
        p.add(date);
        p.add(new JLabel("Menu du déjeuner (3 max/jour) :"));
        p.add(type);
        p.add(new JLabel("Description :"));
        p.add(description);
        p.add(new JLabel("Prix (Ar) :"));
        p.add(prix);

        int choix = JOptionPane.showConfirmDialog(this, p,
                existant == null ? "Nouveau menu" : "Modifier le menu",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choix != JOptionPane.OK_OPTION) return null;

        try {
            Date d = Date.valueOf(date.getText().trim());
            double montant = Double.parseDouble(prix.getText().trim().replace(',', '.'));
            String texte = description.getText().trim();
            if (texte.isEmpty() || montant < 0) throw new IllegalArgumentException();
            return new Menu(existant == null ? 0 : existant.getId(), d,
                    (String) type.getSelectedItem(), texte, montant);
        } catch (IllegalArgumentException ex) {
            Ui.info(this, "Données invalides : date au format aaaa-mm-jj, description obligatoire, "
                    + "prix = nombre positif.");
            return null;
        }
    }
}
