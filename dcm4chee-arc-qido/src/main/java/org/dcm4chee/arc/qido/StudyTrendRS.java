package org.dcm4chee.arc.qido;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.dcm4chee.arc.query.QueryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Stateless
@Path("/aets/{aet}/rs/studies/trend")
@Produces(MediaType.APPLICATION_JSON)
public class StudyTrendRS {

    private static final Logger LOG = LoggerFactory.getLogger(StudyTrendRS.class);

    @Inject
    private QueryService queryService;

    private static final DateTimeFormatter DB_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter OUT_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * Example:
     * GET /aets/{aet}/rs/studies/trend?time_period=last_week&year=&month=
     * Accepts query params:
     *  - time_period (legacy) or view_type: "week" or "month"
     *  - month: "YYYY-MM" when view_type=month
     *  - modality (optional)
     *  - sending_aet (optional)
     */
    @GET
    public Response getStudyTrend(
            @PathParam("aet") String aet,
            @QueryParam("time_period") String timePeriod,
            @QueryParam("view_type") @DefaultValue("week") String viewTypeParam,
            @QueryParam("month") String monthParam,
            @QueryParam("modality") String modality,
            @QueryParam("sending_aet") String sendingAet
    ) {
        try {
            String viewType = viewTypeParam;
            if (timePeriod != null && !timePeriod.isBlank()) {
                if ("last_week".equalsIgnoreCase(timePeriod) || "week".equalsIgnoreCase(timePeriod)) {
                    viewType = "week";
                } else if ("month".equalsIgnoreCase(timePeriod)) {
                    viewType = "month";
                }
            }

            LocalDate startDate;
            LocalDate endDate;
            String periodLabel;
            String periodType;

            if ("month".equalsIgnoreCase(viewType) && monthParam != null && !monthParam.isBlank()) {
                YearMonth ym = YearMonth.parse(monthParam);
                startDate = ym.atDay(1);
                endDate = ym.atEndOfMonth();
                periodLabel = ym.getMonth().toString() + " " + ym.getYear();
                periodType = "month";
            } else {
                endDate = LocalDate.now();
                startDate = endDate.minusDays(6);
                periodLabel = "Last 7 Days";
                periodType = "week";
            }

            List<String> allDbDates = new ArrayList<>();
            List<String> allOutDates = new ArrayList<>();
            LocalDate cursor = startDate;
            while (!cursor.isAfter(endDate)) {
                allDbDates.add(cursor.format(DB_DATE_FMT));
                allOutDates.add(cursor.format(OUT_DATE_FMT));
                cursor = cursor.plusDays(1);
            }

            List<Object[]> rows = queryService.getStudyCountsForRange(
                    startDate.format(DB_DATE_FMT),
                    endDate.format(DB_DATE_FMT),
                    modality,
                    sendingAet
            );

            Map<String, Integer> countsByDate = new HashMap<>();
            if (rows != null) {
                for (Object[] r : rows) {
                    String d = (r[0] == null) ? null : r[0].toString();
                    Number cnt = (r[1] == null) ? 0 : (Number) r[1];
                    if (d != null) countsByDate.put(d, cnt.intValue());
                }
            }

            List<String> labels = new ArrayList<>();
            List<Integer> counts = new ArrayList<>();
            List<String> rawDates = new ArrayList<>();

            for (int i = 0; i < allDbDates.size(); i++) {
                String dbDate = allDbDates.get(i);
                String outDate = allOutDates.get(i);
                rawDates.add(outDate);
                counts.add(countsByDate.getOrDefault(dbDate, 0));

                LocalDate dt = LocalDate.parse(outDate, OUT_DATE_FMT);
                if ("month".equalsIgnoreCase(periodType)) {
                    labels.add(String.valueOf(dt.getDayOfMonth()));
                } else {
                    labels.add(String.format("%02d/%02d", dt.getMonthValue(), dt.getDayOfMonth()));
                }
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("labels", labels);
            response.put("counts", counts);
            response.put("raw_dates", rawDates);
            response.put("period_type", periodType);
            response.put("period_label", periodLabel);
            response.put("total_days", labels.size());

            Map<String, String> dateRange = new HashMap<>();
            dateRange.put("start", startDate.toString());
            dateRange.put("end", endDate.toString());
            response.put("date_range", dateRange);

            Map<String, Object> filters = new HashMap<>();
            filters.put("modality", modality);
            filters.put("sending_aet", sendingAet);
            response.put("filters", filters);

            return Response.ok(response).build();

        } catch (Throwable t) {
            LOG.error("Failed to produce study trend for AET {}: {}", aet, t.getMessage(), t);
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("success", false);
            err.put("error", t.getMessage());
            err.put("labels", Collections.emptyList());
            err.put("counts", Collections.emptyList());
            err.put("raw_dates", Collections.emptyList());
            err.put("period_type", "week");
            err.put("period_label", "Last 7 Days");
            err.put("total_days", 0);
            Map<String, String> dateRange = new HashMap<>();
            dateRange.put("start", "");
            dateRange.put("end", "");
            err.put("date_range", dateRange);
            return Response.serverError().entity(err).build();
        }
    }
}
