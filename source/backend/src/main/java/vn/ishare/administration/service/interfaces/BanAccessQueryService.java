package vn.ishare.administration.service.interfaces;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.administration.dto.response.BanAccessView;
public interface BanAccessQueryService { BanAccessView currentForSelf(CurrentUser actor); }
