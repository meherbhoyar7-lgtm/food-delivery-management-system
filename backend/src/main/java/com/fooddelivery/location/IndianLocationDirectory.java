package com.fooddelivery.location;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Canonical location directory for CraveRoute's supported Indian cities and localities.
 * Ensures strict city/state normalization without ever guessing ambiguous addresses or inventing coordinates.
 */
public final class IndianLocationDirectory {

    public record LocationHub(
            String id,
            String locality,
            String city,
            String state,
            String country,
            String postalCode,
            double latitude,
            double longitude,
            String sampleStreetAddress
    ) {
    }

    public record ResolvedLocation(
            String locality,
            String city,
            String state,
            String country,
            String postalCode,
            Double latitude,
            Double longitude
    ) {
    }

    public static final String DEFAULT_COUNTRY = "India";

    private static final List<LocationHub> HUBS = List.of(
            // City 0: Bengaluru, Karnataka
            new LocationHub("blr-indiranagar", "Indiranagar", "Bengaluru", "Karnataka", "India", "560038", 12.9784, 77.6408, "100 Feet Road, Indiranagar, Bengaluru"),
            new LocationHub("blr-koramangala", "Koramangala", "Bengaluru", "Karnataka", "India", "560034", 12.9352, 77.6245, "80 Feet Road, Koramangala 4th Block, Bengaluru"),
            new LocationHub("blr-hsr", "HSR Layout", "Bengaluru", "Karnataka", "India", "560102", 12.9121, 77.6446, "27th Main Road, HSR Layout, Bengaluru"),
            new LocationHub("blr-mg-road", "MG Road", "Bengaluru", "Karnataka", "India", "560001", 12.9756, 77.6066, "Church Street, MG Road, Bengaluru"),

            // City 1: Hyderabad, Telangana
            new LocationHub("hyd-jubilee", "Jubilee Hills", "Hyderabad", "Telangana", "India", "500033", 17.4326, 78.4071, "Road No. 36, Jubilee Hills, Hyderabad"),
            new LocationHub("hyd-banjara", "Banjara Hills", "Hyderabad", "Telangana", "India", "500034", 17.4156, 78.4347, "Road No. 12, Banjara Hills, Hyderabad"),
            new LocationHub("hyd-madhapur", "Madhapur", "Hyderabad", "Telangana", "India", "500081", 17.4486, 78.3908, "Hitech City Main Road, Madhapur, Hyderabad"),
            new LocationHub("hyd-gachibowli", "Gachibowli", "Hyderabad", "Telangana", "India", "500032", 17.4401, 78.3489, "Gachibowli Financial District, Hyderabad"),

            // City 2: Vijayawada, Andhra Pradesh
            new LocationHub("vja-benz", "Benz Circle", "Vijayawada", "Andhra Pradesh", "India", "520010", 16.4997, 80.6561, "MG Road, Benz Circle, Vijayawada"),
            new LocationHub("vja-governorpet", "Governorpet", "Vijayawada", "Andhra Pradesh", "India", "520002", 16.5122, 80.6305, "Eluru Road, Governorpet, Vijayawada"),
            new LocationHub("vja-labbipet", "Labbipet", "Vijayawada", "Andhra Pradesh", "India", "520010", 16.5034, 80.6462, "Labbipet Main Road, Vijayawada"),
            new LocationHub("vja-patamata", "Patamata", "Vijayawada", "Andhra Pradesh", "India", "520010", 16.4939, 80.6656, "Patamata High School Road, Vijayawada"),

            // City 3: Guntur, Andhra Pradesh
            new LocationHub("gnt-brodipet", "Brodipet", "Guntur", "Andhra Pradesh", "India", "522002", 16.3067, 80.4365, "4th Lane, Brodipet, Guntur"),
            new LocationHub("gnt-lakshmipuram", "Lakshmipuram", "Guntur", "Andhra Pradesh", "India", "522007", 16.3082, 80.4267, "Lakshmipuram Main Road, Guntur"),
            new LocationHub("gnt-arundelpet", "Arundelpet", "Guntur", "Andhra Pradesh", "India", "522002", 16.3049, 80.4404, "Arundelpet 6th Line, Guntur"),
            new LocationHub("gnt-pattabhipuram", "Pattabhipuram", "Guntur", "Andhra Pradesh", "India", "522006", 16.3016, 80.4225, "Pattabhipuram Main Road, Guntur"),

            // City 4: Chennai, Tamil Nadu
            new LocationHub("che-tnagar", "T. Nagar", "Chennai", "Tamil Nadu", "India", "600017", 13.0418, 80.2341, "Usman Road, T. Nagar, Chennai"),
            new LocationHub("che-annanagar", "Anna Nagar", "Chennai", "Tamil Nadu", "India", "600040", 13.0850, 80.2101, "2nd Avenue, Anna Nagar, Chennai"),
            new LocationHub("che-nungambakkam", "Nungambakkam", "Chennai", "Tamil Nadu", "India", "600034", 13.0569, 80.2425, "Khader Nawaz Khan Road, Nungambakkam, Chennai"),
            new LocationHub("che-adyar", "Adyar", "Chennai", "Tamil Nadu", "India", "600020", 13.0012, 80.2565, "Lattice Bridge Road, Adyar, Chennai"),

            // City 5: Mumbai, Maharashtra
            new LocationHub("bom-bandra", "Bandra West", "Mumbai", "Maharashtra", "India", "400050", 19.0596, 72.8295, "Pali Hill Road, Bandra West, Mumbai"),
            new LocationHub("bom-andheri", "Andheri West", "Mumbai", "Maharashtra", "India", "400053", 19.1364, 72.8296, "Link Road, Andheri West, Mumbai"),
            new LocationHub("bom-colaba", "Colaba", "Mumbai", "Maharashtra", "India", "400005", 18.9067, 72.8147, "Colaba Causeway, Colaba, Mumbai"),
            new LocationHub("bom-powai", "Powai", "Mumbai", "Maharashtra", "India", "400076", 19.1176, 72.9060, "Hiranandani Gardens, Powai, Mumbai"),

            // City 6: Delhi, Delhi
            new LocationHub("del-cp", "Connaught Place", "Delhi", "Delhi", "India", "110001", 28.6315, 77.2167, "Block B Inner Circle, Connaught Place, Delhi"),
            new LocationHub("del-hauzkhas", "Hauz Khas", "Delhi", "Delhi", "India", "110016", 28.5494, 77.2001, "Hauz Khas Village Road, Delhi"),
            new LocationHub("del-gk1", "Greater Kailash 1", "Delhi", "Delhi", "India", "110048", 28.5482, 77.2373, "M-Block Market, Greater Kailash 1, Delhi"),
            new LocationHub("del-rajouri", "Rajouri Garden", "Delhi", "Delhi", "India", "110027", 28.6419, 77.1219, "Rajouri Garden Main Market, Delhi"),

            // City 7: Pune, Maharashtra
            new LocationHub("pnq-kp", "Koregaon Park", "Pune", "Maharashtra", "India", "411001", 18.5362, 73.8940, "Lane 7, Koregaon Park, Pune"),
            new LocationHub("pnq-shivajinagar", "Shivajinagar", "Pune", "Maharashtra", "India", "411005", 18.5308, 73.8475, "FC Road, Shivajinagar, Pune"),
            new LocationHub("pnq-baner", "Baner", "Pune", "Maharashtra", "India", "411045", 18.5590, 73.7868, "High Street, Baner, Pune"),
            new LocationHub("pnq-vimannagar", "Viman Nagar", "Pune", "Maharashtra", "India", "411014", 18.5679, 73.9143, "Viman Nagar Datta Mandir Chowk, Pune"),

            // City 8: Kolkata, West Bengal
            new LocationHub("ccu-parkstreet", "Park Street", "Kolkata", "West Bengal", "India", "700016", 22.5519, 88.3532, "Park Street, Mirza Ghalib Junction, Kolkata"),
            new LocationHub("ccu-saltlake", "Salt Lake", "Kolkata", "West Bengal", "India", "700091", 22.5735, 88.4331, "Sector V, Salt Lake, Kolkata"),
            new LocationHub("ccu-gariahat", "Gariahat", "Kolkata", "West Bengal", "India", "700019", 22.5179, 88.3652, "Hindustan Park, Gariahat, Kolkata"),
            new LocationHub("ccu-ballygunge", "Ballygunge", "Kolkata", "West Bengal", "India", "700019", 22.5280, 88.3659, "Ballygunge Circular Road, Kolkata"),

            // City 9: Visakhapatnam, Andhra Pradesh
            new LocationHub("vtz-rkbeach", "RK Beach", "Visakhapatnam", "Andhra Pradesh", "India", "530003", 17.7143, 83.3237, "Beach Road, RK Beach, Visakhapatnam"),
            new LocationHub("vtz-mvp", "MVP Colony", "Visakhapatnam", "Andhra Pradesh", "India", "530017", 17.7413, 83.3347, "Sector 4, MVP Colony, Visakhapatnam"),
            new LocationHub("vtz-dwaraka", "Dwaraka Nagar", "Visakhapatnam", "Andhra Pradesh", "India", "530016", 17.7289, 83.3072, "Dwaraka Nagar 2nd Lane, Visakhapatnam"),
            new LocationHub("vtz-siripuram", "Siripuram", "Visakhapatnam", "Andhra Pradesh", "India", "530003", 17.7219, 83.3156, "Siripuram Junction, Visakhapatnam"),

            // City 10: Kochi, Kerala
            new LocationHub("cok-ravipuram", "Ravipuram", "Kochi", "Kerala", "India", "682016", 9.9673, 76.2882, "MG Road, Ravipuram, Kochi"),
            new LocationHub("cok-fortkochi", "Fort Kochi", "Kochi", "Kerala", "India", "682001", 9.9658, 76.2421, "Princess Street, Fort Kochi, Kochi"),
            new LocationHub("cok-kakkanad", "Kakkanad", "Kochi", "Kerala", "India", "682030", 10.0159, 76.3419, "Seaport Airport Road, Kakkanad, Kochi"),
            new LocationHub("cok-panampilly", "Panampilly Nagar", "Kochi", "Kerala", "India", "682036", 9.9615, 76.2943, "SA Road, Panampilly Nagar, Kochi"),

            // City 11: Jaipur, Rajasthan
            new LocationHub("jai-miroad", "MI Road", "Jaipur", "Rajasthan", "India", "302001", 26.9163, 75.8110, "MI Road, Panch Batti, Jaipur"),
            new LocationHub("jai-malviya", "Malviya Nagar", "Jaipur", "Rajasthan", "India", "302017", 26.8549, 75.8243, "Gaurav Tower Marg, Malviya Nagar, Jaipur"),
            new LocationHub("jai-vaishali", "Vaishali Nagar", "Jaipur", "Rajasthan", "India", "302021", 26.9114, 75.7440, "Vaishali Nagar Central Spine, Jaipur"),
            new LocationHub("jai-cscheme", "C-Scheme", "Jaipur", "Rajasthan", "India", "302001", 26.9068, 75.7995, "C-Scheme Ahinsa Circle, Jaipur")
    );

    private static final Map<String, String> CITY_STATE_MAP = new LinkedHashMap<>();
    private static final Map<String, String> CITY_ALIAS_MAP = new LinkedHashMap<>();

    static {
        for (LocationHub hub : HUBS) {
            CITY_STATE_MAP.putIfAbsent(hub.city().toLowerCase(Locale.ROOT), hub.state());
            CITY_ALIAS_MAP.putIfAbsent(hub.city().toLowerCase(Locale.ROOT), hub.city());
        }
        CITY_ALIAS_MAP.put("bangalore", "Bengaluru");
        CITY_ALIAS_MAP.put("bombay", "Mumbai");
        CITY_ALIAS_MAP.put("madras", "Chennai");
        CITY_ALIAS_MAP.put("calcutta", "Kolkata");
        CITY_ALIAS_MAP.put("vizag", "Visakhapatnam");
        CITY_ALIAS_MAP.put("vishakhapatnam", "Visakhapatnam");
        CITY_ALIAS_MAP.put("cochin", "Kochi");
        CITY_ALIAS_MAP.put("new delhi", "Delhi");
    }

    private IndianLocationDirectory() {
    }

    public static List<LocationHub> getAllHubs() {
        return HUBS;
    }

    public static LocationHub findHub(String city, int streetIdx) {
        String normalizedCity = normalizeCity(city);
        List<LocationHub> cityHubs = HUBS.stream()
                .filter(h -> h.city().equalsIgnoreCase(normalizedCity))
                .toList();
        if (cityHubs.isEmpty()) {
            throw new IllegalArgumentException("Unknown city in SeedDatasetCatalog: " + city);
        }
        return cityHubs.get(streetIdx % cityHubs.size());
    }

    public static String normalizeCity(String rawCity) {
        if (rawCity == null || rawCity.isBlank()) {
            return null;
        }
        String trimmed = rawCity.trim();
        String mapped = CITY_ALIAS_MAP.get(trimmed.toLowerCase(Locale.ROOT));
        return mapped != null ? mapped : trimmed;
    }

    public static String normalizeState(String rawState, String normalizedCity) {
        if (rawState != null && !rawState.isBlank()) {
            return rawState.trim();
        }
        if (normalizedCity != null) {
            return CITY_STATE_MAP.get(normalizedCity.toLowerCase(Locale.ROOT));
        }
        return null;
    }

    /**
     * Resolves structured location ONLY when an address string unambiguously identifies a known city
     * (never guesses ambiguous street names like "MG Road" or numeric fragments like "42").
     */
    public static Optional<ResolvedLocation> resolveFromAddressStrict(String address) {
        if (address == null || address.isBlank()) {
            return Optional.empty();
        }
        String lower = address.toLowerCase(Locale.ROOT);

        // First check exact hub street or unambiguous locality + city match
        for (LocationHub hub : HUBS) {
            if (lower.contains(hub.city().toLowerCase(Locale.ROOT))
                    && lower.contains(hub.locality().toLowerCase(Locale.ROOT))) {
                return Optional.of(new ResolvedLocation(
                        hub.locality(),
                        hub.city(),
                        hub.state(),
                        hub.country(),
                        hub.postalCode(),
                        hub.latitude(),
                        hub.longitude()
                ));
            }
        }

        // Next check unambiguous city token / alias boundary
        String matchedCity = null;
        for (Map.Entry<String, String> entry : CITY_ALIAS_MAP.entrySet()) {
            if (containsWordBoundary(lower, entry.getKey())) {
                matchedCity = entry.getValue();
                break;
            }
        }
        if (matchedCity == null) {
            return Optional.empty();
        }

        String finalCity = matchedCity;
        String resolvedState = CITY_STATE_MAP.get(finalCity.toLowerCase(Locale.ROOT));
        String resolvedLocality = null;
        String resolvedPostal = null;
        Double resolvedLat = null;
        Double resolvedLng = null;

        for (LocationHub hub : HUBS) {
            if (hub.city().equals(finalCity) && lower.contains(hub.locality().toLowerCase(Locale.ROOT))) {
                resolvedLocality = hub.locality();
                resolvedPostal = hub.postalCode();
                resolvedLat = hub.latitude();
                resolvedLng = hub.longitude();
                break;
            }
        }

        return Optional.of(new ResolvedLocation(
                resolvedLocality,
                finalCity,
                resolvedState,
                DEFAULT_COUNTRY,
                resolvedPostal,
                resolvedLat,
                resolvedLng
        ));
    }

    /**
     * Resolves normalized location data for create/update operations without inventing unknown fields.
     */
    public static ResolvedLocation resolveForSave(
            String address,
            String rawLocality,
            String rawCity,
            String rawState,
            String rawCountry,
            String rawPostalCode,
            Double latitude,
            Double longitude
    ) {
        String normCity = normalizeCity(rawCity);
        String normLocality = rawLocality != null && !rawLocality.isBlank() ? rawLocality.trim() : null;
        String normState = normalizeState(rawState, normCity);
        String normCountry = rawCountry != null && !rawCountry.isBlank()
                ? rawCountry.trim()
                : (normCity != null && CITY_STATE_MAP.containsKey(normCity.toLowerCase(Locale.ROOT)) ? DEFAULT_COUNTRY : null);
        String normPostal = rawPostalCode != null && !rawPostalCode.isBlank() ? rawPostalCode.trim() : null;
        Double resolvedLat = latitude;
        Double resolvedLng = longitude;

        if (normCity == null) {
            Optional<ResolvedLocation> strictFromAddress = resolveFromAddressStrict(address);
            if (strictFromAddress.isPresent()) {
                ResolvedLocation detected = strictFromAddress.get();
                normCity = detected.city();
                if (normLocality == null) {
                    normLocality = detected.locality();
                }
                if (normState == null) {
                    normState = detected.state();
                }
                if (normCountry == null) {
                    normCountry = detected.country();
                }
                if (normPostal == null) {
                    normPostal = detected.postalCode();
                }
                if (resolvedLat == null && resolvedLng == null) {
                    resolvedLat = detected.latitude();
                    resolvedLng = detected.longitude();
                }
            }
        } else if (normLocality != null && (resolvedLat == null || resolvedLng == null || normPostal == null)) {
            for (LocationHub hub : HUBS) {
                if (hub.city().equalsIgnoreCase(normCity) && hub.locality().equalsIgnoreCase(normLocality)) {
                    if (normPostal == null) {
                        normPostal = hub.postalCode();
                    }
                    if (resolvedLat == null && resolvedLng == null) {
                        resolvedLat = hub.latitude();
                        resolvedLng = hub.longitude();
                    }
                    break;
                }
            }
        }

        return new ResolvedLocation(
                normLocality,
                normCity,
                normState,
                normCountry,
                normPostal,
                resolvedLat,
                resolvedLng
        );
    }

    private static boolean containsWordBoundary(String haystack, String needle) {
        int idx = haystack.indexOf(needle);
        while (idx >= 0) {
            boolean startOk = idx == 0 || !Character.isLetterOrDigit(haystack.charAt(idx - 1));
            int end = idx + needle.length();
            boolean endOk = end == haystack.length() || !Character.isLetterOrDigit(haystack.charAt(end));
            if (startOk && endOk) {
                return true;
            }
            idx = haystack.indexOf(needle, idx + 1);
        }
        return false;
    }
}
