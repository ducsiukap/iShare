package vn.ishare.group.service.impl;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.group.entity.GroupMember;
import vn.ishare.group.enums.GroupRole;
import vn.ishare.group.repository.*;
import vn.ishare.group.dto.internal.SuccessionPlan;
import vn.ishare.group.service.interfaces.GroupAccountLifecycleService;
import vn.ishare.common.exception.*;
@Service
public class GroupAccountLifecycleServiceImpl implements GroupAccountLifecycleService {
 private final GroupLifecycleRepository groups;private final GroupLifecycleMemberRepository members;
 public GroupAccountLifecycleServiceImpl(GroupLifecycleRepository groups,GroupLifecycleMemberRepository members){this.groups=groups;this.members=members;}
 @Transactional(propagation=Propagation.MANDATORY)
 public SuccessionPlan onDeactivated(long userId,Instant now){
  var transfers=new ArrayList<SuccessionPlan.Transfer>();
  for(long id:members.owned(userId)){
   var group=groups.lock(id).orElseThrow(()->new BusinessException(CommonErrorCode.CONFLICT));if(group.isDeleted())continue;
   var rows=members.lockMembers(id);var owners=rows.stream().filter(row->row.getRole()==GroupRole.OWNER).toList();
   if(owners.size()!=1)throw new BusinessException(CommonErrorCode.CONFLICT);
   var owner=owners.getFirst();if(owner.getUser().getId()!=userId)continue;
   if(rows.size()==1){group.softDelete();continue;}
   var next=successor(rows.stream().filter(row->row.getRole()!=GroupRole.OWNER).toList());
   owner.demoteOwnerToMember();members.flush();next.promoteToOwner();members.flush();transfers.add(new SuccessionPlan.Transfer(next.getUser(),group));
  }
  return new SuccessionPlan(transfers);
 }
 /** G10: Mod appointment (joinedAt fallback), then membership id; no account-status filter. */
 public static GroupMember successor(List<GroupMember> candidates){
  var mods=candidates.stream().filter(row->row.getRole()==GroupRole.GROUP_MOD).toList();
  var eligible=mods.isEmpty()?candidates.stream().filter(row->row.getRole()==GroupRole.MEMBER).toList():mods;
  if(eligible.isEmpty())throw new BusinessException(CommonErrorCode.CONFLICT);
  java.util.function.Function<GroupMember,Instant> seniority=row->mods.isEmpty() || row.getModAppointedAt()==null?row.getJoinedAt():row.getModAppointedAt();
  var sorted=eligible.stream().sorted(Comparator.comparing(seniority).thenComparing(GroupMember::getId)).toList();
  return sorted.getFirst();
 }
}
