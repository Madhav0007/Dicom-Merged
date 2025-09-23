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
@Path("/aets/{aet}/rs/studies/size-trend")
@Produces(MediaType.APPLICATION_JSON)
public class StudySizeTrendRS {

    private static final Logger LOG = LoggerFactory.getLogger(StudySizeTrendRS.class);

    @Inject
    private QueryService queryService;

    private static final DateTimeFormatter DB_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter OUT_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @GET
    public Response getStudySizeTrend(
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

            List<String> allDates = new ArrayList<>();
            LocalDate cur = startDate;
            while (!cur.isAfter(endDate)) {
                allDates.add(cur.format(DB_DATE_FMT));
                cur = cur.plusDays(1);
            }

            List<Object[]> rows = queryService.getStudySizesForRange(
                    startDate.format(DB_DATE_FMT),
                    endDate.format(DB_DATE_FMT),
                    modality,
                    sendingAet
            );

            Map<String, Double> sizesMap = new HashMap<>();
            if (rows != null) {
                for (Object[] r : rows) {
                    if (r == null || r.length < 2) continue;
                    String dateStr = r[0] == null ? null : r[0].toString();
                    Double val = null;
                    if (r[1] instanceof Number) {
                        val = ((Number) r[1]).doubleValue();
                    } else if (r[1] != null) {
                        try {
                            val = Double.parseDouble(r[1].toString());
                        } catch (Exception ignore) { val = 0.0; }
                    } else {
                        val = 0.0;
                    }
                    if (dateStr != null) sizesMap.put(dateStr, val);
                }
            }

            List<String> labels = new ArrayList<>();
            List<Double> sizesMb = new ArrayList<>();
            List<String> rawDates = new ArrayList<>();

            for (String d : allDates) {
                LocalDate dt = LocalDate.parse(d, DB_DATE_FMT);
                rawDates.add(dt.format(OUT_DATE_FMT));
                Double size = sizesMap.getOrDefault(d, 0.0);
                sizesMb.add(Math.round(size * 100.0) / 100.0);
                if ("month".equalsIgnoreCase(periodType)) {
                    labels.add(String.valueOf(dt.getDayOfMonth()));
                } else {
                    labels.add(String.format("%02d/%02d", dt.getMonthValue(), dt.getDayOfMonth()));
                }
            }

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("labels", labels);
            response.put("sizes_mb", sizesMb);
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
            LOG.error("Failed to produce study size trend for AET {}: {}", aet, t.getMessage(), t);
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("success", false);
            err.put("error", t.getMessage());
            return Response.serverError().entity(err).build();
        }
    }
}
