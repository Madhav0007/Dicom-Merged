package org.dcm4chee.arc.qido;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.*;

@Stateless
@Path("/aets/{aet}/rs/mwl")
@Produces(MediaType.APPLICATION_JSON)
public class MwlItemsAllFilters {

    @Inject
    private org.dcm4chee.arc.query.QueryService queryService;

    @GET
    @Path("/list")
    public Response getMwlItems(
            @QueryParam("page") @DefaultValue("1") int page,
            @QueryParam("limit") @DefaultValue("25") int limit,
            @QueryParam("accession_number") String accessionNumber,
            @QueryParam("admission_id") String admissionID,
            @QueryParam("sps_date") String spsDate,
            @QueryParam("start_date") String startDate,
            @QueryParam("end_date") String endDate,
            @QueryParam("start_time") String startTime,
            @QueryParam("end_time") String endTime,
            @QueryParam("study_instance_uid") String studyIuid,
            @QueryParam("modality") String modality,
            @QueryParam("institution") String institution,
            @QueryParam("department") String department,
            @QueryParam("sps_status") Integer spsStatus,
            @QueryParam("worklist_label") String worklistLabel,
            @QueryParam("req_proc_id") String reqProcId,
            @QueryParam("sps_id") String spsId,
            @QueryParam("patient_id") String patientId,
            @QueryParam("patient_name") String patientName
    ) {
        try {
            int safePage = Math.max(1, page);
            int offset = (safePage - 1) * limit;

            long total = queryService.countMwlItemsByFilters(
                    emptyToNull(accessionNumber), emptyToNull(admissionID), emptyToNull(spsDate),
                    emptyToNull(startDate), emptyToNull(endDate), emptyToNull(startTime), emptyToNull(endTime),
                    emptyToNull(studyIuid), emptyToNull(modality), emptyToNull(institution), emptyToNull(department),
                    spsStatus, emptyToNull(worklistLabel), emptyToNull(reqProcId), emptyToNull(spsId),
                    emptyToNull(patientId), emptyToNull(patientName)
            );

            List<Object[]> rows = queryService.queryMwlItemsByFilters(
                    emptyToNull(accessionNumber), emptyToNull(admissionID), emptyToNull(spsDate),
                    emptyToNull(startDate), emptyToNull(endDate), emptyToNull(startTime), emptyToNull(endTime),
                    emptyToNull(studyIuid), emptyToNull(modality), emptyToNull(institution), emptyToNull(department),
                    spsStatus, emptyToNull(worklistLabel), emptyToNull(reqProcId), emptyToNull(spsId),
                    emptyToNull(patientId), emptyToNull(patientName),
                    offset, limit
            );

            List<Map<String, Object>> items = new ArrayList<>();
            for (Object[] r : rows) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("accession_no", r[0]);
                m.put("admission_id", r[1]);
                m.put("sps_start_date", r[2]);
                m.put("sps_start_time", r[3]);
                m.put("study_iuid", r[4]);
                m.put("modality", r[5]);
                m.put("institution", r[6]);
                m.put("department", r[7]);
                m.put("sps_status", r[8] != null ? r[8].toString() : null);
                m.put("worklist_label", r[9]);
                m.put("req_proc_id", r[10]);
                m.put("sps_id", r[11]);
                m.put("created_time", r[12] != null ? r[12].toString() : null);
                m.put("updated_time", r[13] != null ? r[13].toString() : null);
                m.put("patient_name", r[14]);
                items.add(m);
            }

            Map<String, Object> pagination = new HashMap<>();
            int totalPages = (int) ((total + limit - 1) / limit);
            pagination.put("page", safePage);
            pagination.put("limit", limit);
            pagination.put("total_items", total);
            pagination.put("total_pages", totalPages);
            pagination.put("has_next", safePage < totalPages);
            pagination.put("has_prev", safePage > 1);
            pagination.put("next_page", safePage < totalPages ? safePage + 1 : null);
            pagination.put("prev_page", safePage > 1 ? safePage - 1 : null);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("pagination", pagination);
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("total_mwl_items", total);
            summary.put("current_page_items", items.size());
            result.put("summary", summary);
            result.put("mwl_items", items);

            return Response.ok(result).build();
        } catch (Exception e) {
            e.printStackTrace();
            Map<String,Object> err = new HashMap<>();
            err.put("error", e.getMessage());
            return Response.serverError().entity(err).build();
        }
    }


    private String emptyToNull(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }
}
