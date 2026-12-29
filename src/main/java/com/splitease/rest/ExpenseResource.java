package com.splitease.rest;

import com.splitease.dto.ExpenseRequest;
import com.splitease.model.Expense;
import com.splitease.service.ExpenseService;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/** PUT and DELETE /api/expenses/{id} */
@Path("expenses")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ExpenseResource {

    private final ExpenseService service = new ExpenseService();

    /** Same JSON body as POST /api/groups/{id}/expenses */
    @PUT
    @Path("{id}")
    public Expense update(@PathParam("id") int id, ExpenseRequest req) {
        return service.updateExpense(id, req);
    }

    @DELETE
    @Path("{id}")
    public void delete(@PathParam("id") int id) {
        service.deleteExpense(id);
    }
}
