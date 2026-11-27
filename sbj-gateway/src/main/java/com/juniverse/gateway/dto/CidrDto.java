package com.juniverse.gateway.dto;

import java.net.InetAddress;

/**
 * A parsed CIDR range.
 *
 * @param network      the network address (host bits already cleared)
 * @param prefixLength the number of significant bits
 * @author Java Universe
 */
public record CidrDto(InetAddress network, int prefixLength) {

}
