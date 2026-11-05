package com.Mobile.MobileModule.Service;

import com.AuthenticationModule.Repository.EmployeeRepository;
import com.AuthenticationModule.Repository.EnumDeviceDetailRepository;
import com.AuthenticationModule.Repository.EnumDeviceTypeRepository;
import com.AuthenticationModule.Repository.EventRepository;
import com.CommonModule.CommonModule.Entity.Employee;
import com.CommonModule.CommonModule.Entity.EnumDeviceDetail;
import com.CommonModule.CommonModule.Entity.EnumDeviceType;
import com.CommonModule.CommonModule.Entity.Event;
import com.CommonModule.CommonModule.Properties.BusinessProperties;
import com.Mobile.MobileModule.DTO.EventDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class EventServiceImpl implements EventService {
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private EnumDeviceDetailRepository enumDeviceDetailRepository;
    @Autowired
    private EnumDeviceTypeRepository enumDeviceTypeRepository;
    @Autowired
    private BusinessProperties businessProperties;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String getEmployeeTableName() {
        try {
            List<String> tables = jdbcTemplate.query(
                    "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = DATABASE() AND LOWER(TABLE_NAME) = 'employee'",
                    (rs, rowNum) -> rs.getString("TABLE_NAME")
            );
            if (!tables.isEmpty()) {
                return tables.get(0);
            }
        } catch (Exception ignored) {
        }
        return "employee";
    }

    private Map<String, String> getEmployeeRepartoMap() {
        Map<String, String> repartoMap = new HashMap<>();
        String tableName = getEmployeeTableName();
        try {
            List<String> colList = jdbcTemplate.query(
                    "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND LOWER(COLUMN_NAME) = 'reparto'",
                    (rs, rowNum) -> rs.getString("COLUMN_NAME"),
                    tableName
            );
            if (!colList.isEmpty()) {
                String repartoCol = colList.get(0);
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                        "SELECT `employeeId`, `" + repartoCol + "` FROM " + tableName
                );
                for (Map<String, Object> row : rows) {
                    Object idObj = null;
                    Object repObj = null;
                    for (Map.Entry<String, Object> entry : row.entrySet()) {
                        if (entry.getKey().equalsIgnoreCase("employeeId")) {
                            idObj = entry.getValue();
                        } else if (entry.getKey().equalsIgnoreCase("reparto")) {
                            repObj = entry.getValue();
                        }
                    }
                    if (idObj != null && repObj != null) {
                        repartoMap.put(idObj.toString(), repObj.toString());
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return repartoMap;
    }

    @Override
    public ResponseEntity<List<EventDTO>> getEvents() {
        List<Event> events = eventRepository.getEventsOrderByEventTimestamp();
        List<EventDTO> eventDTOList = new ArrayList<>();
        Map<String, String> repartoMap = getEmployeeRepartoMap();

        for (Event event : events) {
            String employeeName = Optional.ofNullable(event.getEmployeeId())
                    .flatMap(employeeRepository::findById)
                    .map(Employee::getEmployeeName)
                    .orElse("UNKNOWN");

            String enumDeviceTypeDesc = Optional.ofNullable(event.getEnumDeviceTypeId())
                    .flatMap(enumDeviceTypeRepository::findById)
                    .map(EnumDeviceType::getDescription)
                    .orElse("UNKNOWN");

            String enumDeviceDetailDesc = Optional.ofNullable(event.getDeviceDetailId())
                    .flatMap(enumDeviceDetailRepository::findById)
                    .map(EnumDeviceDetail::getDescription)
                    .orElse("UNKNOWN");


            EventDTO eventDTO = new EventDTO();
            eventDTO.setEventType(event.getEventType());
            eventDTO.setEventTimeStamp(event.getEventTimestamp());
            eventDTO.setEmployee(employeeName);
            eventDTO.setDeviceId(event.getDeviceId());
            eventDTO.setNote(event.getNote());
            if (event.getEmployeeId() != null) {
                eventDTO.setReparto(repartoMap.get(event.getEmployeeId()));
            }
            if (businessProperties.isTruckingOn()) {
                eventDTO.setObjectId(enumDeviceTypeDesc + " taglia " + enumDeviceDetailDesc);
            } else {
                eventDTO.setObjectId(event.getDeviceId());
            }
            eventDTOList.add(eventDTO);
        }

        return ResponseEntity.ok(eventDTOList);
    }
}
