package org.dcm4chee.arc.qido;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.*;
import java.util.*;
import jakarta.ejb.Stateless;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.dcm4chee.arc.query.QueryService;

@Stateless
@Path("/aets/{aet}/rs/modalities")
@Produces(MediaType.APPLICATION_JSON)
public class SendingModalitiesRS {

    private static final Logger LOG = LoggerFactory.getLogger(ModalitiesRS.class);

    @Inject
    private QueryService queryService;

    /**
     * GET /aets/{aet}/rs/modalities
     * Returns JSON array with "*" first and then distinct modalities from series table.
     *
     * Example response:
     * [ "*", "CR", "CT", "DX", "MR", "OT", "SR", "XA" ]
     */
    @GET
    public Response getModalities(@PathParam("aet") String aet) {
        try {
            List<String> dbModalities = queryService.getModalities();
            List<String> out = new ArrayList<>();

            out.add("*");

            if (dbModalities != null && !dbModalities.isEmpty()) {
                out.addAll(dbModalities);
            }

            return Response.ok(out).build();
        } catch (Throwable t) {
            LOG.error("Failed to get modalities for AET {}: {}", aet, t.getMessage(), t);
            String msg = "Error retrieving modalities: " + (t.getMessage() == null ? "unexpected error" : t.getMessage());
            return Response.serverError()
                    .entity(msg)
                    .type(MediaType.TEXT_PLAIN)
                    .build();
        }
    }
}
