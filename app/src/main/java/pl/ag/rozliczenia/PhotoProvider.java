package pl.ag.rozliczenia;
import android.content.*;import android.database.*;import android.net.Uri;import android.os.ParcelFileDescriptor;import android.provider.OpenableColumns;import java.io.*;import java.util.*;
public class PhotoProvider extends ContentProvider {
 private File file(Uri u){List<String> p=u.getPathSegments();if(p.size()==1&&p.get(0).equals("capture.jpg"))return new File(getContext().getCacheDir(),"capture.jpg");if(p.size()==2&&PhotoStore.validTask(p.get(0))&&PhotoStore.validPhoto(p.get(1)))return new File(new File(new File(getContext().getFilesDir(),"task-photos"),p.get(0)),p.get(1));throw new SecurityException();}
 public boolean onCreate(){return true;}public String getType(Uri u){return "image/jpeg";}
 public Cursor query(Uri u,String[] p,String s,String[] a,String sort){File f=file(u);String[] cols=p==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:p;MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++)row[i]=OpenableColumns.DISPLAY_NAME.equals(cols[i])?f.getName():OpenableColumns.SIZE.equals(cols[i])?f.length():null;c.addRow(row);return c;}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{File f=file(u);if("r".equals(mode))return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);if(!"/capture.jpg".equals(u.getPath()))throw new SecurityException();return ParcelFileDescriptor.open(f,ParcelFileDescriptor.parseMode(mode));}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
