package vn.ishare.post.spi;

/** SPI for cleaning up bookmarks owned by interaction when a post becomes permanently deleted. */
public interface PostBookmarkCleanupPort {
	long deleteForPermanentPost(long postId);
}
