package org.dcm4chee.arc.qido;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;
import java.util.*;
import jakarta.ejb.Stateless;
import org.dcm4chee.arc.query.QueryService;   // adjust package if different
import org.dcm4chee.arc.entity.Instance;      // adjust package to your repo

@Stateless
@Path("/aets/{aet}/rs/studies/{studyUID}/listofids")
public class StudyListOfIdsRS {

    @Inject // or @EJB if needed in your build
    private QueryService queryService;

    // Replace your existing method with this one. Note: use String query params to avoid JAX-RS parse errors.
    // --- paste this method into your StudyListOfIdsRS class (replaces the old GET method) ---

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response listOfIds(@PathParam("aet") String aet,
                              @PathParam("studyUID") String studyUIDParam) {

        // sanitize incoming StudyInstanceUID (removes newline/control chars and trims)
        final String studyUID = sanitize(studyUIDParam);
        if (studyUID == null || studyUID.isEmpty()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("Missing or empty StudyInstanceUID")
                    .type(MediaType.TEXT_PLAIN)
                    .build();
        }

        List<Object[]> rows;
        try {
            rows = queryService.findSeriesAndSopRowsByStudyInstanceUID(studyUID);
        } catch (Throwable t) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity("QueryService error: " + t.getMessage())
                    .type(MediaType.TEXT_PLAIN)
                    .build();
        }
        if (rows == null) rows = Collections.emptyList();

        // group SOPInstanceUIDs by SeriesInstanceUID
        Map<String, List<String>> groups = new LinkedHashMap<>();
        for (Object[] row : rows) {
            if (row == null || row.length < 2) continue;
            String seriesUID = row[0] == null ? null : row[0].toString();
            String sopUID    = row[1] == null ? null : row[1].toString();
            if (seriesUID == null || sopUID == null) continue;
            groups.computeIfAbsent(seriesUID, k -> new ArrayList<>()).add(sopUID);
        }

        // build result JSON
        List<Map<String,Object>> seriesList = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : groups.entrySet()) {
            Map<String,Object> m = new LinkedHashMap<>();
            m.put("SeriesInstanceUID", e.getKey());
            m.put("SOPInstances", e.getValue());
            seriesList.add(m);
        }

        Map<String,Object> result = new LinkedHashMap<>();
        result.put("Series", seriesList);
        result.put("StudyInstanceUID", studyUID);

        return Response.ok(result).build();
    }

// ---------------- helper ----------------

    private String sanitize(String s) {
        if (s == null) return null;
        // remove control chars (newline, carriage return, tab, etc.) and trim spaces
        return s.replaceAll("\\p{Cntrl}", "").trim();
    }
}

