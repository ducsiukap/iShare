package vn.ishare.user.service.interfaces;

import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.request.ReactivateRequest;

public interface ReactivationService {
     PreparedCode prepareCode(String email);

     ReactivationOutcome confirm(ReactivateRequest input);
}
