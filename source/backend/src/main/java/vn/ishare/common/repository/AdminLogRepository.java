package vn.ishare.common.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vn.ishare.common.entity.AdminLog;

/**
 * Internal common persistence boundary for the staged admin audit table.
 * Keep CRUD inside common; public audit contracts provide no edit/delete operation.
 * No command implementation may silently omit the deferred actor/target references.
 */
public interface AdminLogRepository extends JpaRepository<AdminLog, Long>, JpaSpecificationExecutor<AdminLog> {}
