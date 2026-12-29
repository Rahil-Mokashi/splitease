package com.splitease.dto;

/** JSON body of PUT /api/users/{id}/upi. An empty value removes the UPI ID. */
public class UpiRequest {

    private String upiId;

    public UpiRequest() { }

    public String getUpiId() { return upiId; }
    public void setUpiId(String upiId) { this.upiId = upiId; }
}
