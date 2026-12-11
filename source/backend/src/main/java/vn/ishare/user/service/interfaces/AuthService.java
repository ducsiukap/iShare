package vn.ishare.user.service.interfaces;
import vn.ishare.user.dto.request.LoginRequest;
import vn.ishare.user.dto.response.AuthView;
public interface AuthService { AuthView login(LoginRequest request); }
