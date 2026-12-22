package cantine;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Point d'entrée de la version graphique (lancer cette classe, pas Main). */
public class MainGUI {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignore) {
            // on garde l'apparence par défaut
        }

        try {
            Database.initialiser();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                    "Impossible de se connecter à MySQL :\n" + e.getMessage(),
                    "Erreur", JOptionPane.ERROR_MESSAGE);
            return;
        }

        SwingUtilities.invokeLater(() -> new LoginFrame(new CantineService()).setVisible(true));
    }
}
