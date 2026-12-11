package vn.ishare.user.validation;
import java.io.*;
import org.springframework.web.multipart.MultipartFile;
/** Stable original snapshot: validation and upload operate on the same bytes. */
public final class ValidatedAvatar implements MultipartFile {
 private final String name,type;private final byte[] bytes;
 public ValidatedAvatar(MultipartFile source,byte[] bytes){name=source.getOriginalFilename();type=source.getContentType();this.bytes=bytes.clone();}
 public String getName(){return "file";}public String getOriginalFilename(){return name;}public String getContentType(){return type;}public boolean isEmpty(){return bytes.length==0;}public long getSize(){return bytes.length;}
 public byte[] getBytes(){return bytes.clone();}public InputStream getInputStream(){return new ByteArrayInputStream(bytes);}public void transferTo(File target)throws IOException{java.nio.file.Files.write(target.toPath(),bytes);}
}
