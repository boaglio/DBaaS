package com.boaglio.dbaas.rest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.boaglio.dbaas.dto.SQLRequest;
import com.boaglio.dbaas.service.ExecuteQueryService;
import com.google.gson.Gson;


@RestController
public class QueryService {

    private static final String PARAMETER_EXCEPTION = "exception";
    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);

    @Autowired
    private ExecuteQueryService queryService;

    @PostMapping("/api/q")
    public ResponseEntity<String> query(@RequestBody SQLRequest sqlrequest) {

        log.info("SQL request=" + sqlrequest);
        try {
            List<Map<String, Object>> result = queryService.execute(sqlrequest.service(), sqlrequest.method(),
                    sqlrequest.version(), sqlrequest.params());
            if (result.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok(new Gson().toJson(result));
        } catch (Exception e) {
            Map<String, Object> serviceReturn = new HashMap<>();
            serviceReturn.put(PARAMETER_EXCEPTION, e.getMessage());
            HttpStatus status = ExecuteQueryService.MSG_QUERY_NOT_FOUND.equals(e.getMessage())
                    ? HttpStatus.NOT_FOUND
                    : HttpStatus.INTERNAL_SERVER_ERROR;
            return ResponseEntity.status(status).body(new Gson().toJson(serviceReturn));
        }
    }
}
