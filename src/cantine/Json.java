
package cantine;

import java.util.*;

final class Json {
    static String stringify(Object value) {
        if (value == null) return "null";
        if (value instanceof String) return quote((String)value);
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        if (value instanceof Map) {
            StringBuilder b=new StringBuilder("{"); boolean first=true;
            for (Object eo: ((Map<?,?>)value).entrySet()) {
                Map.Entry<?,?> e=(Map.Entry<?,?>)eo;
                if(!first)b.append(","); first=false;
                b.append(quote(String.valueOf(e.getKey()))).append(":").append(stringify(e.getValue()));
            }
            return b.append("}").toString();
        }
        if (value instanceof Iterable) {
            StringBuilder b=new StringBuilder("["); boolean first=true;
            for(Object x:(Iterable<?>)value){if(!first)b.append(",");first=false;b.append(stringify(x));}
            return b.append("]").toString();
        }
        return quote(value.toString());
    }
    private static String quote(String s) {
        StringBuilder b=new StringBuilder("\"");
        for(char c:s.toCharArray()) {
            switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;
            case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;
            default: if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);}
        }
        return b.append("\"").toString();
    }
    static Object parse(String s) { return new Parser(s).value(); }
    private static class Parser {
        final String s; int i=0;
        Parser(String s){this.s=s;}
        void ws(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        Object value(){
            ws(); if(i>=s.length())return null; char c=s.charAt(i);
            if(c=='{')return object(); if(c=='[')return array(); if(c=='"')return string();
            if(s.startsWith("true",i)){i+=4;return true;} if(s.startsWith("false",i)){i+=5;return false;}
            if(s.startsWith("null",i)){i+=4;return null;}
            int st=i; while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;
            String n=s.substring(st,i); try{return n.contains(".")||n.contains("e")||n.contains("E")?Double.valueOf(n):Long.valueOf(n);}catch(Exception e){throw new IllegalArgumentException("JSON invalide à "+st);}
        }
        Map<String,Object> object(){
            Map<String,Object> m=new LinkedHashMap<>(); i++;ws(); if(i<s.length()&&s.charAt(i)=='}'){i++;return m;}
            while(true){ws();String k=string();ws();i++;Object v=value();m.put(k,v);ws();char c=s.charAt(i++);if(c=='}')return m;}
        }
        List<Object> array(){
            List<Object>a=new ArrayList<>();i++;ws();if(i<s.length()&&s.charAt(i)==']'){i++;return a;}
            while(true){a.add(value());ws();char c=s.charAt(i++);if(c==']')return a;}
        }
        String string(){
            i++;StringBuilder b=new StringBuilder();
            while(i<s.length()){char c=s.charAt(i++);if(c=='"')return b.toString();
                if(c=='\\'){char e=s.charAt(i++);switch(e){case '"':case '\\':case '/':b.append(e);break;case 'n':b.append('\n');break;case 'r':b.append('\r');break;case 't':b.append('\t');break;case 'b':b.append('\b');break;case 'f':b.append('\f');break;case 'u':b.append((char)Integer.parseInt(s.substring(i,i+4),16));i+=4;break;default:throw new IllegalArgumentException("Echappement JSON invalide");}}
                else b.append(c);}
            throw new IllegalArgumentException("Chaîne JSON non terminée");
        }
    }
}
