package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import vn.ishare.common.config.properties.FrontendProperties;
import vn.ishare.common.service.interfaces.MailGateway;
import vn.ishare.user.service.interfaces.AuthMailService;

@Service
public class AuthMailServiceImpl implements AuthMailService {
    private final MailGateway gateway;
    private final FrontendProperties frontend;

    public AuthMailServiceImpl(MailGateway gateway, FrontendProperties frontend) {
        this.gateway = gateway;
        this.frontend = frontend;
    }

    @Override
    public void sendVerification(String email, String rawToken) {
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{43}"))
            throw new IllegalArgumentException("Invalid proof");
        var origin = frontend.baseUrl();
        if (!java.util.Set.of("http", "https").contains(origin.getScheme()) || origin.getHost() == null
                || origin.getUserInfo() != null || origin.getQuery() != null || origin.getFragment() != null)
            throw new IllegalStateException("Invalid frontend URL");
        String target = origin.resolve("/verify-email").toASCIIString() + "#token=" + rawToken;
        gateway.send(email, "Xác minh email iShare",
                "Vui lòng mở liên kết để xác minh email. Liên kết có hiệu lực trong 1 giờ.\n" + target);
    }

    @Override
    public void sendReset(String email, String rawToken) {
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{43}"))
            throw new IllegalArgumentException("Invalid proof");
        var origin = frontend.baseUrl();
        if (!java.util.Set.of("http", "https").contains(origin.getScheme()) || origin.getHost() == null
                || origin.getUserInfo() != null || origin.getQuery() != null || origin.getFragment() != null)
            throw new IllegalStateException("Invalid frontend URL");
        gateway.send(email, "Đặt lại mật khẩu iShare", "Liên kết đặt lại mật khẩu có hiệu lực trong 15 phút.\n"
                + origin.resolve("/reset-password").toASCIIString() + "#token=" + rawToken);
    }

    @Override
    public void sendReactivation(String email, String rawCode) {
        if (rawCode == null || !rawCode.matches("[0-9]{6}"))
            throw new IllegalArgumentException("Invalid code");
        gateway.send(email, "Kích hoạt lại tài khoản iShare",
                "Mã kích hoạt lại tài khoản của bạn: " + rawCode + ". Mã có hiệu lực trong 15 phút.");
    }

}
