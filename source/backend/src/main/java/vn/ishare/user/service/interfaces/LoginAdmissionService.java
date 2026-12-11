package vn.ishare.user.service.interfaces;
import vn.ishare.user.dto.internal.CredentialSnapshot;
import vn.ishare.user.dto.response.AuthView;
public interface LoginAdmissionService { AuthView admitAndIssue(CredentialSnapshot snapshot,String device); }
