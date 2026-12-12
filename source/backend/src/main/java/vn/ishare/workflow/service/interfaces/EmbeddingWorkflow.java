package vn.ishare.workflow.service.interfaces;

public interface EmbeddingWorkflow {

	void runInitialCycle();

	void runBackfillCycle();
}
