package cantine;

import java.awt.Component;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Petits outils partagés par toutes les fenêtres Swing. */
public class Ui {

    /** Action pouvant lever une exception (erreur SQL par exemple). */
    public interface Tache {
        void executer() throws Exception;
    }

    /** Modèle de tableau dont les cellules ne sont pas modifiables. */
    public static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int ligne, int colonne) {
                return false;
            }
        };
    }

    /** Crée un bouton : toute exception levée par la tâche s'affiche dans une boîte de dialogue. */
    public static JButton bouton(String texte, Component parent, Tache tache) {
        JButton b = new JButton(texte);
        b.addActionListener(e -> {
            try {
                tache.executer();
            } catch (Exception ex) {
                erreur(parent, ex);
            }
        });
        return b;
    }

    /** Retourne l'ID (colonne 0) de la ligne sélectionnée, ou null si rien n'est sélectionné. */
    public static Integer idSelectionne(Component parent, JTable table, DefaultTableModel modele, String objet) {
        int ligne = table.getSelectedRow();
        if (ligne < 0) {
            info(parent, "Sélectionnez d'abord " + objet + " dans la liste.");
            return null;
        }
        return (Integer) modele.getValueAt(table.convertRowIndexToModel(ligne), 0);
    }

    public static void erreur(Component parent, Exception e) {
        String message = e.getMessage() == null ? e.toString() : e.getMessage();
        JOptionPane.showMessageDialog(parent, message, "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "CantineManager", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirmer(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Confirmation",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
}
