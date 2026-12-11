package vn.ishare.interaction.service.impl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.interaction.repository.InteractionErasureRepository;
import vn.ishare.interaction.service.interfaces.InteractionErasureService;
@Service
public class InteractionErasureServiceImpl implements InteractionErasureService {
 private final InteractionErasureRepository rows;public InteractionErasureServiceImpl(InteractionErasureRepository rows){this.rows=rows;}
 @Transactional(propagation=Propagation.MANDATORY) public ErasureCounts eraseFollowsAndBookmarks(long id){return new ErasureCounts(rows.eraseFollows(id),rows.eraseBookmarks(id));}
}
