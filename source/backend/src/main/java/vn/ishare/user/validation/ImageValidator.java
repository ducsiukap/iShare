package vn.ishare.user.validation;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import vn.ishare.common.exception.*;
@Component
public class ImageValidator {
 public static final long MAX_BYTES=5_000_000;
 public byte[] validateOriginal(MultipartFile file){
  if(file==null || file.isEmpty()) throw new BusinessException(CommonErrorCode.BAD_REQUEST);
  if(file.getSize()>MAX_BYTES) throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE);
  try{
   byte[] bytes;
   try(var input=file.getInputStream()){bytes=input.readNBytes((int)MAX_BYTES+1);}
   if(bytes.length>MAX_BYTES) throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE);
   try(var input=new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))){
    var readers=ImageIO.getImageReaders(input);if(!readers.hasNext()) throw invalid();var reader=readers.next();
    try{
     String format=reader.getFormatName().toLowerCase(Locale.ROOT);String mime=switch(format){case "jpeg","jpg"->"image/jpeg";case "png"->"image/png";case "webp"->"image/webp";default->throw invalid();};
     if(!mime.equalsIgnoreCase(file.getContentType())) throw invalid();
     if(format.equals("webp") && (bytes.length<12 || java.nio.ByteBuffer.wrap(bytes,4,4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt()+8L!=bytes.length)) throw invalid();
     reader.setInput(input,false,true);int width=reader.getWidth(0),height=reader.getHeight(0);
     // Decode budget only; original bytes are never resized or re-encoded.
     if(width<=0 || height<=0 || width>8192 || height>8192 || (long)width*height>16_000_000) throw new BusinessException(CommonErrorCode.PAYLOAD_TOO_LARGE);
     var warned=new AtomicBoolean();reader.addIIOReadWarningListener((source,warning)->warned.set(true));
     var decoded=reader.read(0);if(decoded==null || warned.get()) throw invalid();decoded.flush();return bytes;
    }finally{reader.dispose();}
   }
  }catch(BusinessException failure){throw failure;}catch(IOException | RuntimeException failure){throw invalid();}
 }
 private static BusinessException invalid(){return new BusinessException(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE,"Ảnh không hợp lệ hoặc không thuộc JPEG/PNG/WebP");}
}
