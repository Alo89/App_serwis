package pl.ag.rozliczenia;

import java.io.*;
import java.util.*;
import java.text.Normalizer;
import org.json.*;
import org.w3c.dom.*;

final class FormMapping {
 static final String[] KEYS={"lp","date","number","kind","client","city","assist","share","factor","rate","premia","notes"};
 static final String[] LABELS={"LP","Data akcji","Numer akcji","Rodzaj akcji","Klient","Miejscowość","Asysta","Udział procentowy","Współczynnik udziału","Stawka","Premia","Uwagi"};
 static final String[] DEFAULTS={"A","B","C","D","E","F","G","J","K","L","N","O"};
 static final String[][] ALIASES={
 {"LP","L P","LICZBA PORZADKOWA"},
 {"DATA","DATA AKCJI","DATA WYKONANIA"},
 {"NUMER","NR","NUMER AKCJI","NR AKCJI","NUMER ZADANIA","NR ZADANIA"},
 {"RODZAJ AKCJI","RODZAJ","RODZAJ ZADANIA","CZYNNOŚĆ"},
 {"KLIENT","NAZWA KLIENTA","KONTRAHENT"},
 {"MIEJSCOWOŚĆ","MIASTO"},
 {"ASYSTA","ASYSTENT","POMOCNIK"},
 {"UDZIAŁ %","UDZIAŁ","UDZIAŁ%","UDZIAŁ PROCENTOWY","PROCENT"},
 {"WSPÓŁCZYNNIK","WSPÓŁCZYNNIK UDZIAŁU","UDZIAŁ LICZBOWY","PRZELICZNIK","WSP","WSP."},
 {"STAWKA","STAWKA HISTORYCZNA","STAWKA PREMII"},
 {"PREMIA","KWOTA PREMII","PREMIA ZŁ","PREMIA PLN"},
 {"UWAGI","KOMENTARZ","NOTATKI","UWAGI / KOMENTARZ"}};
 final LinkedHashMap<String,String> columns=new LinkedHashMap<>();
 int header=3,first=5,capacity=70;
 String month="F1",year="H1",sum="K1";
 boolean complete;
 FormMapping(){for(int i=0;i<KEYS.length;i++)columns.put(KEYS[i],DEFAULTS[i]);}
 static String norm(String v){return Normalizer.normalize(v==null?"":v,Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('ł','l').replace('Ł','L').toUpperCase(Locale.ROOT).replaceAll("[\\s\\u00a0]+"," ").trim().replaceFirst("[.:]$","");}
 static String letter(int n){StringBuilder s=new StringBuilder();while(n>0){n--;s.insert(0,(char)('A'+n%26));n/=26;}return s.toString();}
 String get(String key){return columns.getOrDefault(key,"");}
 boolean has(String key){return !get(key).isEmpty();}
 String ref(String key,int row){return get(key)+row;}
 JSONObject json()throws Exception{return new JSONObject().put("columns",new JSONObject(columns)).put("headerRow",header).put("firstRow",first).put("capacity",capacity).put("month",month).put("year",year).put("sum",sum).put("complete",complete);}
 static FormMapping parse(String raw)throws Exception{JSONObject o=new JSONObject(raw);FormMapping m=new FormMapping();JSONObject c=o.getJSONObject("columns");for(String k:KEYS)m.columns.put(k,c.optString(k,"").trim().toUpperCase(Locale.ROOT));m.header=o.getInt("headerRow");m.first=o.getInt("firstRow");m.capacity=o.optInt("capacity",1);m.month=o.optString("month","").trim().toUpperCase(Locale.ROOT);m.year=o.optString("year","").trim().toUpperCase(Locale.ROOT);m.sum=o.optString("sum","").trim().toUpperCase(Locale.ROOT);m.complete=o.optBoolean("complete");m.validate();return m;}
 static boolean validColumn(String s){return s.matches("[A-Z]{1,3}")&&FormExport.col(s)<=16384;}
 static boolean validCell(String s){if(!s.matches("[A-Z]{1,3}[1-9][0-9]{0,6}"))return false;return FormExport.col(s)<=16384&&FormExport.rowNumber(s)<=1048576;}
 void validate()throws Exception{if(header<1||header>10000||first<=header||first>10001||capacity<1||capacity>10000||first+capacity-1>1048576)throw new IOException("Nieprawidłowy zakres wierszy");Set<String> seen=new HashSet<>();for(String v:columns.values())if(!v.isEmpty()&&(!validColumn(v)||!seen.add(v)))throw new IOException("Nieprawidłowa lub powtórzona kolumna: "+v);seen.clear();for(String v:new String[]{month,year,sum})if(!v.isEmpty()&&(!validCell(v)||FormExport.rowNumber(v)>=first||!seen.add(v)))throw new IOException("Komórki podsumowania muszą być różne i znajdować się nad danymi: "+v);}
 static final class Sheet {
  final Document doc;final Map<Integer,Map<Integer,String>> rows=new TreeMap<>();final Map<Integer,Set<Integer>> present=new TreeMap<>();final Map<Integer,Set<Integer>> formulas=new TreeMap<>();int maxCol=15;
  Sheet(Map<String,byte[]> z)throws Exception{doc=Xlsx.doc(z.get(FormExport.sheetPath(z)));List<String> shared=new ArrayList<>();if(z.containsKey("xl/sharedStrings.xml")){NodeList strings=Xlsx.nodes(Xlsx.doc(z.get("xl/sharedStrings.xml")),"si");for(int i=0;i<strings.getLength();i++)shared.add(Xlsx.texts((Element)strings.item(i)));}NodeList cells=Xlsx.nodes(doc,"c");for(int i=0;i<cells.getLength();i++){Element e=(Element)cells.item(i);String ref=e.getAttribute("r");if(!validCell(ref))continue;int r=FormExport.rowNumber(ref),c=FormExport.col(ref);maxCol=Math.max(maxCol,c);present.computeIfAbsent(r,k->new HashSet<>()).add(c);if(Xlsx.nodes(e,"f").getLength()>0)formulas.computeIfAbsent(r,k->new HashSet<>()).add(c);String v=Xlsx.val(e,"v"),t=e.getAttribute("t");if("s".equals(t)){int n=Integer.parseInt(v);if(n<0||n>=shared.size())throw new IOException("Nieprawidłowe napisy XLSX");v=shared.get(n);}else if("inlineStr".equals(t))v=Xlsx.texts(e);if(!v.trim().isEmpty())rows.computeIfAbsent(r,k->new TreeMap<>()).put(c,v);}}
  Map<Integer,String> labels(int r){return rows.getOrDefault(r,Collections.emptyMap());}
  boolean exists(String ref){return validCell(ref)&&present.getOrDefault(FormExport.rowNumber(ref),Collections.emptySet()).contains(FormExport.col(ref));}
  boolean hasFormula(String ref){return validCell(ref)&&formulas.getOrDefault(FormExport.rowNumber(ref),Collections.emptySet()).contains(FormExport.col(ref));}
 }
 static boolean matches(String label,int i){String n=norm(label);if(n.isEmpty())return false;for(String alias:ALIASES[i])if(n.equals(norm(alias)))return true;return false;}
 static Map<String,String> match(Sheet s,int r){LinkedHashMap<String,String> out=new LinkedHashMap<>();Set<String> taken=new HashSet<>();for(int i=0;i<KEYS.length;i++){ArrayList<String> options=new ArrayList<>();for(Map.Entry<Integer,String> e:s.labels(r).entrySet())if(matches(e.getValue(),i))options.add(letter(e.getKey()));String v=options.size()==1&&!taken.contains(options.get(0))?options.get(0):"";out.put(KEYS[i],v);if(!v.isEmpty())taken.add(v);}return out;}
 static FormMapping detect(Sheet s)throws Exception{FormMapping m=new FormMapping();int best=-1;for(int r:s.rows.keySet()){if(r>200)break;Map<String,String> v=match(s,r);int score=0;for(String col:v.values())if(!col.isEmpty())score++;if(score>best||(score==best&&r==3)){m.header=r;m.columns.clear();m.columns.putAll(v);best=score;}}if(best<=0){m.header=3;for(String k:KEYS)m.columns.put(k,"");}m.first=m.header+1;
 // Legacy templates have a separate units row; formula-bearing first data row is a stronger signal.
 for(int r=m.header+1;r<=m.header+4;r++){boolean hit=false;for(String k:new String[]{"factor","rate","premia"})if(m.has(k)&&s.hasFormula(m.ref(k,r)))hit=true;if(hit){m.first=r;break;}}
 if(m.first==m.header+1&&m.header==3&&s.present.containsKey(5)&&!s.formulas.getOrDefault(5,Collections.emptySet()).isEmpty())m.first=5;
 // If the previous layout moved, do not assume top summary cells belong to it.
 boolean legacy=m.header==3&&m.first==5;for(int i=0;i<KEYS.length;i++)if(m.has(KEYS[i])&&!DEFAULTS[i].equals(m.get(KEYS[i])))legacy=false;
 m.month=legacy&&s.exists("F1")?"F1":"";m.year=legacy&&s.exists("H1")?"H1":"";m.sum=legacy&&s.hasFormula("K1")?"K1":"";
 // A top-row SUM formula targeting the mapped premium column identifies the total safely.
 if(m.has("premia")){ArrayList<String> found=new ArrayList<>();for(Map.Entry<Integer,Set<Integer>> e:s.formulas.entrySet()){if(e.getKey()>=m.first)continue;for(int col:e.getValue()){String ref=letter(col)+e.getKey(),f=FormExport.getFormula(s.doc,ref).replace("$","").toUpperCase(Locale.ROOT);if(f.matches(".*SUM\\(\\s*"+m.get("premia")+m.first+"\\s*:\\s*"+m.get("premia")+"[0-9]+\\s*\\).*"))found.add(ref);}}if(found.size()==1)m.sum=found.get(0);}
 m.capacity=capacity(s,m);m.complete=best==KEYS.length&&legacy&& !m.month.isEmpty()&&!m.year.isEmpty()&&!m.sum.isEmpty();m.validate();return m;}
 static int capacity(Sheet s,FormMapping m){int n=0;Set<Integer> selected=new HashSet<>();for(String v:m.columns.values())if(!v.isEmpty())selected.add(FormExport.col(v));for(int r=m.first;r<m.first+10000;r++){Set<Integer> p=s.present.get(r);if(p==null)break;if(!selected.isEmpty()&&Collections.disjoint(p,selected))break;n++;}return Math.max(1,n);}
 static JSONObject describe(Sheet s,FormMapping m,String filename)throws Exception{JSONObject o=m.json();JSONArray rows=new JSONArray();int count=0;for(Map.Entry<Integer,Map<Integer,String>> e:s.rows.entrySet()){if(e.getKey()>200||count++>=200)break;JSONObject labels=new JSONObject();for(Map.Entry<Integer,String> c:e.getValue().entrySet())labels.put(letter(c.getKey()),c.getValue());rows.put(new JSONObject().put("row",e.getKey()).put("labels",labels));}return o.put("rows",rows).put("maxCol",Math.min(s.maxCol,16384)).put("filename",filename);}
}
