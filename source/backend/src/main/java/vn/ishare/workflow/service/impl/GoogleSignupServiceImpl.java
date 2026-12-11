package vn.ishare.workflow.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.workflow.service.interfaces.*;
import vn.ishare.user.integration.google.GoogleContinuationStore;
import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.AuthView;

@Service
public class GoogleSignupServiceImpl implements GoogleSignupService {
     private final GoogleContinuationStore continuations;
     private final AccountWorkflowService workflow;

     public GoogleSignupServiceImpl(GoogleContinuationStore continuations, AccountWorkflowService workflow) {
          this.continuations = continuations;
          this.workflow = workflow;
     }

     @Override
     @Transactional(propagation = Propagation.NEVER)
     public AuthView register(GoogleSignupRequest request, String browserProof) {
          var lease = continuations.reserve(request.continuationHandle(), browserProof);
          try {
               return workflow.registerGoogle(lease, request);
          } catch (RuntimeException failure) {
               continuations.uncertain(lease);
               throw failure;
          }
     }
}
