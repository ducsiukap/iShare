package vn.ishare.interaction.service.interfaces;
public interface InteractionErasureService {record ErasureCounts(int follows,int bookmarks){} ErasureCounts eraseFollowsAndBookmarks(long userId);}
