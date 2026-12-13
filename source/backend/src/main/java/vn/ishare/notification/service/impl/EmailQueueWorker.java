package vn.ishare.notification.service.impl;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import vn.ishare.notification.repository.NotificationEmailRepository;
import vn.ishare.common.service.interfaces.MailGateway;
import vn.ishare.user.service.interfaces.UserSettingsService;
@Service
public class EmailQueueWorker {
 private final NotificationEmailRepository emails;private final EmailQueueWriteTx writes;private final MailGateway mail;private final UserSettingsService users;private final Clock clock;
 private final vn.ishare.user.service.interfaces.UserLifecycleService lifecycle;private final vn.ishare.common.config.properties.FrontendProperties frontend;
 private final AtomicBoolean running=new AtomicBoolean();
 public EmailQueueWorker(NotificationEmailRepository emails,EmailQueueWriteTx writes,MailGateway mail,UserSettingsService users,Clock clock,vn.ishare.user.service.interfaces.UserLifecycleService lifecycle,vn.ishare.common.config.properties.FrontendProperties frontend){this.frontend=frontend;this.lifecycle=lifecycle;this.emails=emails;this.writes=writes;this.mail=mail;this.users=users;this.clock=clock;}
 public void processBatch(){
  if(!running.compareAndSet(false,true)) return;
  try{
   for(long id:emails.ready(clock.instant().minusSeconds(60),PageRequest.of(0,50))){
    try{
     var attempt=writes.claim(id,clock.instant());if(attempt==null) continue;
     boolean sent=false,permanent=false;
     try{
      var address=attempt.type()==vn.ishare.notification.enums.EmailEventType.DELETION_WARNING?lifecycle.warningEmailAddress(attempt.recipientId(),attempt.lifecycleCycle()):users.eventEmailAddress(attempt.recipientId());
      if(address.isEmpty()) permanent=true;
      else{
       if(attempt.type()==vn.ishare.notification.enums.EmailEventType.DELETION_WARNING){
        mail.send(address.get(),"iShare — Cảnh báo trước khi xóa tài khoản","Tài khoản của bạn sẽ hết thời hạn kích hoạt lại lúc "+attempt.lifecycleCycle().plus(java.time.Duration.ofDays(14))+". Vui lòng kích hoạt lại tài khoản trước thời hạn này nếu bạn muốn tiếp tục sử dụng.");
       }else if(attempt.type()==vn.ishare.notification.enums.EmailEventType.BANNED){
        String link=attempt.appealLink()==null?"":frontend.baseUrl().resolve(attempt.appealLink()).toString();
        mail.send(address.get(),"iShare — Tài khoản của bạn đã bị ban","Tài khoản của bạn đã bị ban lúc "+attempt.occurredAt()+". Nếu bạn cho rằng đây là nhầm lẫn, bạn có thể gửi khiếu nại tại: "+link);
       }else{
       String action=attempt.type()==vn.ishare.notification.enums.EmailEventType.PASSWORD_CHANGED?"Mật khẩu đã được thay đổi":"Tài khoản Google đã được liên kết";
       mail.send(address.get(),"iShare — "+action,action+" lúc "+attempt.occurredAt()+". Nếu bạn không thực hiện thao tác này, hãy kiểm tra bảo mật tài khoản iShare của bạn.");}
       sent=true;
      }
     }catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(EmailQueueWorker.class).warn("Security email delivery unconfirmed");}
     writes.finish(attempt,sent,permanent);
    }catch(RuntimeException failure){org.slf4j.LoggerFactory.getLogger(EmailQueueWorker.class).warn("Security email attempt persistence unconfirmed");}
   }
  }finally{running.set(false);}
 }
}
