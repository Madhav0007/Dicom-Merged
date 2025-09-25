package org.dcm4chee.arc.qido;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;
import org.dcm4chee.arc.query.QueryService;

import java.util.*;

@Stateless
@Path("/aets/{aet}/rs/studiesallfilters")
@Produces(MediaType.APPLICATION_JSON)
public class StudyAllFilters {

    @Inject
    private QueryService queryService;

    @GET
    public Response getStudies(
            @PathParam("aet") String aet,
            @QueryParam("page") @DefaultValue("1") int pageParam,
            @QueryParam("limit") @DefaultValue("25") int limit,
            @QueryParam("sending_aet") String sendingAet,
            @QueryParam("study_date") String studyDate,
            @QueryParam("start_date") String startDate,
            @QueryParam("end_date") String endDate,
            @QueryParam("start_time") String startTime,
            @QueryParam("end_time") String endTime,
            @QueryParam("study_instance_uid") String studyIuid,
            @QueryParam("patient_id") String patientId,
            @QueryParam("patient_name") String patientName,
            @QueryParam("modality") String modality,
            @QueryParam("accession_number") String accessionNumber,
            @QueryParam("referring_physician_name") String referringPhysicianName
    ) {
        try {
            int page = Math.max(1, pageParam) - 1;
            limit = Math.max(1, limit);

            Map<String, Object> filters = new HashMap<>();
            filters.put("sending_aet", normalizeBlank(sendingAet));
            filters.put("study_date", normalizeBlank(studyDate));
            filters.put("start_date", normalizeBlank(startDate));
            filters.put("end_date", normalizeBlank(endDate));
            filters.put("start_time", normalizeBlank(startTime));
            filters.put("end_time", normalizeBlank(endTime));
            filters.put("study_instance_uid", normalizeBlank(studyIuid));
            filters.put("patient_id", normalizeBlank(patientId));
            filters.put("patient_name", normalizeBlank(patientName));
            filters.put("modality", normalizeBlank(modality));
            filters.put("accession_number", normalizeBlank(accessionNumber));
            filters.put("referring_physician_name", normalizeBlank(referringPhysicianName));

            Map<String, Object> result = queryService.findStudies(page, limit, filters);

            @SuppressWarnings("unchecked")
            List<Object[]> rows = (List<Object[]>) result.get("rows");
            long totalCount = (Long) result.get("totalCount");
            double totalSizeMB = (Double) result.get("totalSizeMB");

            Map<String, Map<String, Object>> studyMap = new LinkedHashMap<>();

            for (Object[] row : rows) {
                String studyIUID = (String) row[0];
                Map<String, Object> s = studyMap.getOrDefault(studyIUID, new LinkedHashMap<>());
                s.putIfAbsent("study_iuid", studyIUID);
                s.putIfAbsent("study_id", row[1]);
                s.putIfAbsent("study_date", row[2]);
                s.putIfAbsent("study_time", row[3]);
                s.putIfAbsent("study_desc", row[4]);
                s.putIfAbsent("patient_name", row[5]);
                s.putIfAbsent("patient_id", row[6]);
                s.putIfAbsent("study_size_bytes", 0L);
                s.putIfAbsent("sending_aets", new HashSet<String>());
                s.putIfAbsent("modalities", new HashSet<String>());

                Number sizeBytes = row[7] instanceof Number ? (Number) row[7] : 0;
                long newSize = ((Number) s.get("study_size_bytes")).longValue() + sizeBytes.longValue();
                s.put("study_size_bytes", newSize);

                String aetValue = (String) row[8];
                if (aetValue != null) ((Set<String>) s.get("sending_aets")).add(aetValue);

                String modalityValue = (String) row[9];
                if (modalityValue != null) ((Set<String>) s.get("modalities")).add(modalityValue);

                studyMap.put(studyIUID, s);
            }

            List<Map<String, Object>> studies = new ArrayList<>();
            for (Map<String, Object> s : studyMap.values()) {
                long sizeBytesLong = ((Number) s.get("study_size_bytes")).longValue();
                s.put("study_size_mb", Math.round((sizeBytesLong / 1000000.0) * 100.0) / 100.0);
                s.put("sending_aets", new ArrayList<>((Set<String>) s.get("sending_aets")));
                s.put("modalities", new ArrayList<>((Set<String>) s.get("modalities")));
                studies.add(s);
            }

            int totalPages = (int) ((totalCount + limit - 1) / limit);
            boolean hasNext = pageParam < totalPages;
            boolean hasPrev = pageParam > 1;

            Map<String, Object> pagination = new LinkedHashMap<>();
            pagination.put("page", pageParam);
            pagination.put("limit", limit);
            pagination.put("total_items", totalCount);
            pagination.put("total_pages", totalPages);
            pagination.put("has_next", hasNext);
            pagination.put("has_prev", hasPrev);
            pagination.put("next_page", hasNext ? pageParam + 1 : null);
            pagination.put("prev_page", hasPrev ? pageParam - 1 : null);

            long currentPageSizeBytes = studies.stream()
                    .mapToLong(s -> ((Number) s.get("study_size_bytes")).longValue())
                    .sum();

            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("total_studies", totalCount);
            summary.put("total_size_mb", Math.round(totalSizeMB * 100.0) / 100.0);
            summary.put("current_page_studies", studies.size());
            summary.put("current_page_size_mb", Math.round((currentPageSizeBytes / 1000000.0) * 100.0) / 100.0);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("pagination", pagination);
            response.put("summary", summary);
            response.put("studies", studies);

            return Response.ok(response).build();

        } catch (Throwable t) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("success", false);
            err.put("error", t.getMessage());
            return Response.serverError().entity(err).build();
        }
    }

    private String normalizeBlank(String v) {
        if (v == null) return null;
        v = v.trim();
        return v.isEmpty() ? null : v;
    }
}
