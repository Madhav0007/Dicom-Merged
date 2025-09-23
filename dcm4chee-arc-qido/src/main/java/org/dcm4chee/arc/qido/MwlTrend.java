package org.dcm4chee.arc.qido;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Stateless
@Path("/aets/{aet}/rs/mwl")
@Produces(MediaType.APPLICATION_JSON)
public class MwlTrend {

    @Inject
    private org.dcm4chee.arc.query.QueryService queryService;

    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter OUT_ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @GET
    @Path("/trend")
    public Response getMwlTrend(
            @QueryParam("time_period") String timePeriod,
            @QueryParam("year") String year,
            @QueryParam("month") String month
    ) {
        try {
            // default to last_week
            boolean isMonth = "month".equalsIgnoreCase(emptyToNull(timePeriod));
            LocalDate startDate;
            LocalDate endDate;
            String periodLabel;
            String periodType;

            if (isMonth && year != null && month != null && !year.trim().isEmpty() && !month.trim().isEmpty()) {
                int y = Integer.parseInt(year.trim());
                int m = Integer.parseInt(month.trim());
                startDate = LocalDate.of(y, m, 1);
                endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());
                periodLabel = startDate.getMonth().toString() + " " + y; // e.g. SEPTEMBER 2025
                periodType = "month";
            } else {
                // last 7 days: today and previous 6 days
                endDate = LocalDate.now();
                startDate = endDate.minusDays(6);
                periodLabel = "Last 7 Days";
                periodType = "week";
            }

            // Build list of all dates in range as YYYYMMDD strings
            List<String> allDatesYYYYMMDD = new ArrayList<>();
            List<String> rawDates = new ArrayList<>();
            LocalDate cur = startDate;
            while (!cur.isAfter(endDate)) {
                allDatesYYYYMMDD.add(cur.format(YYYYMMDD));
                rawDates.add(cur.format(OUT_ISO));
                cur = cur.plusDays(1);
            }

            // Query DB for counts (JPQL via QueryService)
            String startYYYY = startDate.format(YYYYMMDD);
            String endYYYY = endDate.format(YYYYMMDD);
            List<Object[]> rows = queryService.getMwlCountsBetween(startYYYY, endYYYY);

            // Map result (date YYYYMMDD -> count)
            Map<String, Integer> countsMap = new HashMap<>();
            if (rows != null) {
                for (Object[] r : rows) {
                    if (r == null || r.length < 2) continue;
                    String d = r[0] == null ? null : r[0].toString();
                    Number n = (Number) r[1];
                    countsMap.put(d, n == null ? 0 : n.intValue());
                }
            }

            // Prepare labels and counts in order of allDatesYYYYMMDD
            List<String> labels = new ArrayList<>();
            List<Integer> counts = new ArrayList<>();
            for (String dstr : allDatesYYYYMMDD) {
                LocalDate dt = LocalDate.parse(dstr, YYYYMMDD);
                rawDates.add(dt.format(OUT_ISO)); // already added above but safe
                // label formatting
                String label = periodType.equals("month") ? String.valueOf(dt.getDayOfMonth()) : dt.format(DateTimeFormatter.ofPattern("MM/dd"));
                labels.add(label);
                counts.add(countsMap.getOrDefault(dstr, 0));
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("labels", labels);
            result.put("counts", counts);
            result.put("raw_dates", allDatesToIso(allDatesYYYYMMDD));
            result.put("period_type", periodType);
            result.put("period_label", periodLabel);
            result.put("total_days", labels.size());
            Map<String,String> dateRange = new LinkedHashMap<>();
            dateRange.put("start", startDate.format(OUT_ISO));
            dateRange.put("end", endDate.format(OUT_ISO));
            result.put("date_range", dateRange);

            return Response.ok(result).build();
        } catch (Exception e) {
            e.printStackTrace();
            Map<String, Object> err = new HashMap<>();
            err.put("success", false);
            err.put("error", e.getMessage());
            return Response.serverError().entity(err).build();
        }
    }

    private static List<String> allDatesToIso(List<String> yyyymmddList) {
        List<String> out = new ArrayList<>(yyyymmddList.size());
        for (String s : yyyymmddList) {
            LocalDate dt = LocalDate.parse(s, YYYYMMDD);
            out.add(dt.format(OUT_ISO));
        }
        return out;
    }

    private String emptyToNull(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }
}
