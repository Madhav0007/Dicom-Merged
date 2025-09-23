package org.dcm4chee.arc.qido;

import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Collections;
import java.util.List;

@Stateless
@Path("/aets/{aet}/rs/mwl")
@Produces(MediaType.APPLICATION_JSON)
public class MwlModalities {

    @Inject
    private org.dcm4chee.arc.query.QueryService queryService;

    /**
     * GET /aets/{aet}/rs/mwl/modalities
     * Returns a JSON array of distinct MWL modalities.
     */
    @GET
    @Path("/modalities")
    public Response modalities() {
        try {
            List<String> list = queryService.listDistinctMwlModalities();
            if (list == null) list = Collections.emptyList();
            return Response.ok(list).build();
        } catch (Exception e) {
            e.printStackTrace();
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Collections.singletonMap("error", e.getMessage()))
                    .build();
        }
    }
}
