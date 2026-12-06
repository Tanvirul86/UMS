package ums.service;
import jakarta.servlet.http.HttpServletRequest;
import java.net.SocketException;
import java.util.Map;

public interface RequestService {

    String getClientIp(HttpServletRequest request);
    Map<String, String> getIPAndMac();

}