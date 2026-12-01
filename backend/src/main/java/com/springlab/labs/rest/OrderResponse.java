package com.springlab.labs.rest;

import java.util.List;

import com.springlab.common.RequestTrace.Event;

record OrderResponse(String requestId, boolean accepted, long productId, int quantity, String customerName,
                     List<Event> trace) {
}
