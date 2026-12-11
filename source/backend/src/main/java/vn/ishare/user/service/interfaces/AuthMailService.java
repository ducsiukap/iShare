package vn.ishare.user.service.interfaces;
public interface AuthMailService { void sendVerification(String email,String rawToken);  void sendReset(String email,String rawToken);
 void sendReactivation(String email,String rawCode);
}
