package cn.iocoder.yudao.module.haiyu.dal.mysql.operations;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 门店服务工单、交通违章与订单异常台账数据访问。 */
@Mapper
public interface OperationsDeskMapper {

    List<TicketRow> selectTickets(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                  @Param("status") Integer status, @Param("after") long after);

    int updateTicketStatus(@Param("tenant") long tenant, @Param("storeId") long storeId,
                           @Param("id") long id, @Param("status") int status,
                           @Param("assigneeStaffId") Long assigneeStaffId,
                           @Param("closedAt") LocalDateTime closedAt);

    List<ViolationRow> selectViolations(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                        @Param("status") Integer status, @Param("after") long after);

    String selectStoreVehiclePlate(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                   @Param("vehicleId") long vehicleId);

    Long selectStoreOrderCustomer(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                  @Param("orderId") long orderId);

    int insertViolation(@Param("tenant") long tenant, @Param("violationNo") String violationNo,
                        @Param("externalRef") String externalRef, @Param("vehicleId") long vehicleId,
                        @Param("plateNo") String plateNo, @Param("storeId") long storeId,
                        @Param("orderId") Long orderId, @Param("customerId") Long customerId,
                        @Param("occurredAt") LocalDateTime occurredAt, @Param("deadlineAt") LocalDateTime deadlineAt,
                        @Param("locationDescription") String locationDescription,
                        @Param("violationDescription") String violationDescription,
                        @Param("evidenceFileId") Long evidenceFileId,
                        @Param("fineCent") long fineCent, @Param("status") int status);

    int updateViolationStatus(@Param("tenant") long tenant, @Param("storeId") long storeId,
                              @Param("id") long id, @Param("status") int status,
                              @Param("orderId") Long orderId, @Param("customerId") Long customerId);

    List<IncidentRow> selectIncidents(@Param("tenant") long tenant, @Param("storeId") long storeId,
                                      @Param("status") Integer status, @Param("after") long after);

    record TicketRow(Long id, String ticketNo, Long customerId, Long orderId, Long assigneeStaffId,
                     Integer ticketType, Integer sourceType, Integer priority, String subject,
                     String description, LocalDateTime deadlineAt, LocalDateTime closedAt,
                     Integer status, LocalDateTime gmtCreate) {
    }

    record ViolationRow(Long id, String violationNo, String externalRef, Long vehicleId, String plateNo,
                        Long orderId, Long customerId, LocalDateTime occurredAt, LocalDateTime deadlineAt,
                        String locationDescription, String violationDescription, Long evidenceFileId,
                        Long fineCent, Long deductCent, Integer status, LocalDateTime gmtCreate) {
    }

    record IncidentRow(Long id, String incidentNo, Long orderId, Long vehicleId, Long customerId,
                       Integer incidentType, Long assigneeStaffId, LocalDateTime occurredAt,
                       LocalDateTime deadlineAt, LocalDateTime closedAt, String liabilityNote,
                       Long chargeCent, String description, Integer status, LocalDateTime gmtCreate) {
    }
}
