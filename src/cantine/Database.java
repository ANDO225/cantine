
package cantine;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;

/** Stockage local JSON : aucune base SQL ni serveur externe. */
public class Database {
    private static final Path FICHIER = Paths.get(System.getenv().getOrDefault("DATA_DIR", "data"), "database.json");
    private static Map<String,Object> donnees;
    private static int prochainId;

    public static synchronized void initialiser() throws SQLException {
        try {
            Files.createDirectories(FICHIER.getParent());
            if (Files.exists(FICHIER)) {
                String contenu = new String(Files.readAllBytes(FICHIER), StandardCharsets.UTF_8);
                Object obj = Json.parse(contenu);
                donnees = (Map<String,Object>) obj;
            } else {
                donnees = new LinkedHashMap<>();
            }
            for(String table: Arrays.asList("admin","eleves","menus","repas","paiements"))
                if (!(donnees.get(table) instanceof List)) donnees.put(table,new ArrayList<Map<String,Object>>());
            if (liste("admin").isEmpty()) {
                Map<String,Object> a=new LinkedHashMap<>();
                a.put("id",1); a.put("username","admin"); a.put("mot_de_passe",Admin.hacher("admin123"));
                liste("admin").add(a);
            }
            migrerMenus();
            prochainId=1;
            for(String table:Arrays.asList("admin","eleves","menus","repas","paiements"))
                for(Map<String,Object> m:liste(table)) prochainId=Math.max(prochainId, entier(m.get("id"))+1);
            sauvegarder();
        } catch(Exception e) { throw new SQLException("Impossible d'initialiser la base JSON : "+e.getMessage(),e); }
    }

    /** Anciennes données (petit-déjeuner / déjeuner / dîner) : on les renumérote en MENU_1, MENU_2, MENU_3 par date. */
    private static void migrerMenus() {
        Map<String,Integer> compteur=new HashMap<>();
        List<String> valides=Arrays.asList(Menu.TYPES);
        for(Map<String,Object> m:liste("menus")) if(valides.contains(chaine(m.get("type_repas")))) compteur.merge(chaine(m.get("date_menu")),1,Integer::sum);
        for(Map<String,Object> m:liste("menus")) {
            if(valides.contains(chaine(m.get("type_repas")))) continue;
            String d=chaine(m.get("date_menu"));
            int n=compteur.merge(d,1,Integer::sum);
            m.put("type_repas","MENU_"+Math.min(n,3));
        }
    }

    @SuppressWarnings("unchecked")
    static List<Map<String,Object>> liste(String table) {
        if(donnees==null) try { initialiser(); } catch(SQLException e){throw new RuntimeException(e);}
        return (List<Map<String,Object>>) donnees.get(table);
    }
    static synchronized int nouvelId(){return prochainId++;}
    static synchronized void sauvegarder() throws SQLException {
        try {
            Files.createDirectories(FICHIER.getParent());
            Path temporaire=Paths.get(FICHIER.toString()+".tmp");
            Files.write(temporaire, Json.stringify(donnees).getBytes(StandardCharsets.UTF_8));
            try { Files.move(temporaire,FICHIER,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
            catch(AtomicMoveNotSupportedException e){Files.move(temporaire,FICHIER,StandardCopyOption.REPLACE_EXISTING);}
        } catch(IOException e){throw new SQLException("Erreur d'écriture du fichier JSON",e);}
    }
    static int entier(Object v){return v==null?0:((Number)v).intValue();}
    static double decimal(Object v){return v==null?0:((Number)v).doubleValue();}
    static String chaine(Object v){return v==null?"":String.valueOf(v);}
    static Map<String,Object> objet(Object... p){
        Map<String,Object> m=new LinkedHashMap<>();
        for(int i=0;i<p.length;i+=2)m.put((String)p[i],p[i+1]);
        return m;
    }
}
