export interface DeliveryLocation {
  id: string;
  label: string;
  locality: string;
  city: string;
  state: string;
  country: string;
  postalCode?: string;
  latitude?: number;
  longitude?: number;
  isCustom?: boolean;
}

export interface CitySummary {
  city: string;
  state: string;
  defaultHubId: string;
  areaLabel: string;
  heroTagline: string;
}

// 48 verified Indian locality hubs across 12 CraveRoute cities (mirrored by GET /api/locations)
export const LOCATION_HUBS: DeliveryLocation[] = [
  // Bengaluru
  {
    id: 'blr-indiranagar',
    label: 'Indiranagar, Bengaluru',
    locality: 'Indiranagar',
    city: 'Bengaluru',
    state: 'Karnataka',
    country: 'India',
    postalCode: '560038',
    latitude: 12.9784,
    longitude: 77.6408,
  },
  {
    id: 'blr-koramangala',
    label: 'Koramangala, Bengaluru',
    locality: 'Koramangala',
    city: 'Bengaluru',
    state: 'Karnataka',
    country: 'India',
    postalCode: '560034',
    latitude: 12.9352,
    longitude: 77.6245,
  },
  {
    id: 'blr-hsr',
    label: 'HSR Layout, Bengaluru',
    locality: 'HSR Layout',
    city: 'Bengaluru',
    state: 'Karnataka',
    country: 'India',
    postalCode: '560102',
    latitude: 12.9121,
    longitude: 77.6446,
  },
  {
    id: 'blr-mg-road',
    label: 'MG Road, Bengaluru',
    locality: 'MG Road',
    city: 'Bengaluru',
    state: 'Karnataka',
    country: 'India',
    postalCode: '560001',
    latitude: 12.9756,
    longitude: 77.6066,
  },

  // Hyderabad
  {
    id: 'hyd-banjara',
    label: 'Banjara Hills, Hyderabad',
    locality: 'Banjara Hills',
    city: 'Hyderabad',
    state: 'Telangana',
    country: 'India',
    postalCode: '500034',
    latitude: 17.4156,
    longitude: 78.4347,
  },
  {
    id: 'hyd-jubilee',
    label: 'Jubilee Hills, Hyderabad',
    locality: 'Jubilee Hills',
    city: 'Hyderabad',
    state: 'Telangana',
    country: 'India',
    postalCode: '500033',
    latitude: 17.4326,
    longitude: 78.4071,
  },
  {
    id: 'hyd-madhapur',
    label: 'Madhapur, Hyderabad',
    locality: 'Madhapur',
    city: 'Hyderabad',
    state: 'Telangana',
    country: 'India',
    postalCode: '500081',
    latitude: 17.4486,
    longitude: 78.3908,
  },
  {
    id: 'hyd-gachibowli',
    label: 'Gachibowli, Hyderabad',
    locality: 'Gachibowli',
    city: 'Hyderabad',
    state: 'Telangana',
    country: 'India',
    postalCode: '500032',
    latitude: 17.4401,
    longitude: 78.3489,
  },

  // Vijayawada
  {
    id: 'vja-benz',
    label: 'Benz Circle, Vijayawada',
    locality: 'Benz Circle',
    city: 'Vijayawada',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '520010',
    latitude: 16.4997,
    longitude: 80.6561,
  },
  {
    id: 'vja-governorpet',
    label: 'Governorpet, Vijayawada',
    locality: 'Governorpet',
    city: 'Vijayawada',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '520002',
    latitude: 16.5122,
    longitude: 80.6305,
  },
  {
    id: 'vja-labbipet',
    label: 'Labbipet, Vijayawada',
    locality: 'Labbipet',
    city: 'Vijayawada',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '520010',
    latitude: 16.5034,
    longitude: 80.6462,
  },
  {
    id: 'vja-patamata',
    label: 'Patamata, Vijayawada',
    locality: 'Patamata',
    city: 'Vijayawada',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '520010',
    latitude: 16.4939,
    longitude: 80.6656,
  },

  // Guntur
  {
    id: 'gnt-brodipet',
    label: 'Brodipet, Guntur',
    locality: 'Brodipet',
    city: 'Guntur',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '522002',
    latitude: 16.3067,
    longitude: 80.4365,
  },
  {
    id: 'gnt-lakshmipuram',
    label: 'Lakshmipuram, Guntur',
    locality: 'Lakshmipuram',
    city: 'Guntur',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '522007',
    latitude: 16.3082,
    longitude: 80.4267,
  },
  {
    id: 'gnt-arundelpet',
    label: 'Arundelpet, Guntur',
    locality: 'Arundelpet',
    city: 'Guntur',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '522002',
    latitude: 16.3049,
    longitude: 80.4404,
  },
  {
    id: 'gnt-pattabhipuram',
    label: 'Pattabhipuram, Guntur',
    locality: 'Pattabhipuram',
    city: 'Guntur',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '522006',
    latitude: 16.3016,
    longitude: 80.4225,
  },

  // Chennai
  {
    id: 'che-tnagar',
    label: 'T. Nagar, Chennai',
    locality: 'T. Nagar',
    city: 'Chennai',
    state: 'Tamil Nadu',
    country: 'India',
    postalCode: '600017',
    latitude: 13.0418,
    longitude: 80.2341,
  },
  {
    id: 'che-annanagar',
    label: 'Anna Nagar, Chennai',
    locality: 'Anna Nagar',
    city: 'Chennai',
    state: 'Tamil Nadu',
    country: 'India',
    postalCode: '600040',
    latitude: 13.085,
    longitude: 80.2101,
  },
  {
    id: 'che-nungambakkam',
    label: 'Nungambakkam, Chennai',
    locality: 'Nungambakkam',
    city: 'Chennai',
    state: 'Tamil Nadu',
    country: 'India',
    postalCode: '600034',
    latitude: 13.0569,
    longitude: 80.2425,
  },
  {
    id: 'che-adyar',
    label: 'Adyar, Chennai',
    locality: 'Adyar',
    city: 'Chennai',
    state: 'Tamil Nadu',
    country: 'India',
    postalCode: '600020',
    latitude: 13.0012,
    longitude: 80.2565,
  },

  // Mumbai
  {
    id: 'bom-bandra',
    label: 'Bandra West, Mumbai',
    locality: 'Bandra West',
    city: 'Mumbai',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '400050',
    latitude: 19.0596,
    longitude: 72.8295,
  },
  {
    id: 'bom-andheri',
    label: 'Andheri West, Mumbai',
    locality: 'Andheri West',
    city: 'Mumbai',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '400053',
    latitude: 19.1364,
    longitude: 72.8296,
  },
  {
    id: 'bom-colaba',
    label: 'Colaba, Mumbai',
    locality: 'Colaba',
    city: 'Mumbai',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '400005',
    latitude: 18.9067,
    longitude: 72.8147,
  },
  {
    id: 'bom-powai',
    label: 'Powai, Mumbai',
    locality: 'Powai',
    city: 'Mumbai',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '400076',
    latitude: 19.1176,
    longitude: 72.906,
  },

  // Delhi
  {
    id: 'del-cp',
    label: 'Connaught Place, Delhi',
    locality: 'Connaught Place',
    city: 'Delhi',
    state: 'Delhi',
    country: 'India',
    postalCode: '110001',
    latitude: 28.6315,
    longitude: 77.2167,
  },
  {
    id: 'del-hauzkhas',
    label: 'Hauz Khas, Delhi',
    locality: 'Hauz Khas',
    city: 'Delhi',
    state: 'Delhi',
    country: 'India',
    postalCode: '110016',
    latitude: 28.5494,
    longitude: 77.2001,
  },
  {
    id: 'del-gk1',
    label: 'Greater Kailash 1, Delhi',
    locality: 'Greater Kailash 1',
    city: 'Delhi',
    state: 'Delhi',
    country: 'India',
    postalCode: '110048',
    latitude: 28.5482,
    longitude: 77.2373,
  },
  {
    id: 'del-rajouri',
    label: 'Rajouri Garden, Delhi',
    locality: 'Rajouri Garden',
    city: 'Delhi',
    state: 'Delhi',
    country: 'India',
    postalCode: '110027',
    latitude: 28.6419,
    longitude: 77.1219,
  },

  // Pune
  {
    id: 'pnq-kp',
    label: 'Koregaon Park, Pune',
    locality: 'Koregaon Park',
    city: 'Pune',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '411001',
    latitude: 18.5362,
    longitude: 73.894,
  },
  {
    id: 'pnq-shivajinagar',
    label: 'Shivajinagar, Pune',
    locality: 'Shivajinagar',
    city: 'Pune',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '411005',
    latitude: 18.5308,
    longitude: 73.8475,
  },
  {
    id: 'pnq-baner',
    label: 'Baner, Pune',
    locality: 'Baner',
    city: 'Pune',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '411045',
    latitude: 18.559,
    longitude: 73.7868,
  },
  {
    id: 'pnq-vimannagar',
    label: 'Viman Nagar, Pune',
    locality: 'Viman Nagar',
    city: 'Pune',
    state: 'Maharashtra',
    country: 'India',
    postalCode: '411014',
    latitude: 18.5679,
    longitude: 73.9143,
  },

  // Kolkata
  {
    id: 'ccu-parkstreet',
    label: 'Park Street, Kolkata',
    locality: 'Park Street',
    city: 'Kolkata',
    state: 'West Bengal',
    country: 'India',
    postalCode: '700016',
    latitude: 22.5519,
    longitude: 88.3532,
  },
  {
    id: 'ccu-saltlake',
    label: 'Salt Lake, Kolkata',
    locality: 'Salt Lake',
    city: 'Kolkata',
    state: 'West Bengal',
    country: 'India',
    postalCode: '700091',
    latitude: 22.5735,
    longitude: 88.4331,
  },
  {
    id: 'ccu-gariahat',
    label: 'Gariahat, Kolkata',
    locality: 'Gariahat',
    city: 'Kolkata',
    state: 'West Bengal',
    country: 'India',
    postalCode: '700019',
    latitude: 22.5179,
    longitude: 88.3652,
  },
  {
    id: 'ccu-ballygunge',
    label: 'Ballygunge, Kolkata',
    locality: 'Ballygunge',
    city: 'Kolkata',
    state: 'West Bengal',
    country: 'India',
    postalCode: '700019',
    latitude: 22.528,
    longitude: 88.3659,
  },

  // Visakhapatnam
  {
    id: 'vtz-rkbeach',
    label: 'RK Beach, Visakhapatnam',
    locality: 'RK Beach',
    city: 'Visakhapatnam',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '530003',
    latitude: 17.7143,
    longitude: 83.3237,
  },
  {
    id: 'vtz-mvp',
    label: 'MVP Colony, Visakhapatnam',
    locality: 'MVP Colony',
    city: 'Visakhapatnam',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '530017',
    latitude: 17.7413,
    longitude: 83.3347,
  },
  {
    id: 'vtz-dwaraka',
    label: 'Dwaraka Nagar, Visakhapatnam',
    locality: 'Dwaraka Nagar',
    city: 'Visakhapatnam',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '530016',
    latitude: 17.7289,
    longitude: 83.3072,
  },
  {
    id: 'vtz-siripuram',
    label: 'Siripuram, Visakhapatnam',
    locality: 'Siripuram',
    city: 'Visakhapatnam',
    state: 'Andhra Pradesh',
    country: 'India',
    postalCode: '530003',
    latitude: 17.7219,
    longitude: 83.3156,
  },

  // Kochi
  {
    id: 'cok-fortkochi',
    label: 'Fort Kochi, Kochi',
    locality: 'Fort Kochi',
    city: 'Kochi',
    state: 'Kerala',
    country: 'India',
    postalCode: '682001',
    latitude: 9.9658,
    longitude: 76.2421,
  },
  {
    id: 'cok-ravipuram',
    label: 'Ravipuram, Kochi',
    locality: 'Ravipuram',
    city: 'Kochi',
    state: 'Kerala',
    country: 'India',
    postalCode: '682016',
    latitude: 9.9673,
    longitude: 76.2882,
  },
  {
    id: 'cok-kakkanad',
    label: 'Kakkanad, Kochi',
    locality: 'Kakkanad',
    city: 'Kochi',
    state: 'Kerala',
    country: 'India',
    postalCode: '682030',
    latitude: 10.0159,
    longitude: 76.3419,
  },
  {
    id: 'cok-panampilly',
    label: 'Panampilly Nagar, Kochi',
    locality: 'Panampilly Nagar',
    city: 'Kochi',
    state: 'Kerala',
    country: 'India',
    postalCode: '682036',
    latitude: 9.9615,
    longitude: 76.2943,
  },

  // Jaipur
  {
    id: 'jai-cscheme',
    label: 'C-Scheme, Jaipur',
    locality: 'C-Scheme',
    city: 'Jaipur',
    state: 'Rajasthan',
    country: 'India',
    postalCode: '302001',
    latitude: 26.9068,
    longitude: 75.7995,
  },
  {
    id: 'jai-miroad',
    label: 'MI Road, Jaipur',
    locality: 'MI Road',
    city: 'Jaipur',
    state: 'Rajasthan',
    country: 'India',
    postalCode: '302001',
    latitude: 26.9163,
    longitude: 75.811,
  },
  {
    id: 'jai-malviya',
    label: 'Malviya Nagar, Jaipur',
    locality: 'Malviya Nagar',
    city: 'Jaipur',
    state: 'Rajasthan',
    country: 'India',
    postalCode: '302017',
    latitude: 26.8549,
    longitude: 75.8243,
  },
  {
    id: 'jai-vaishali',
    label: 'Vaishali Nagar, Jaipur',
    locality: 'Vaishali Nagar',
    city: 'Jaipur',
    state: 'Rajasthan',
    country: 'India',
    postalCode: '302021',
    latitude: 26.9114,
    longitude: 75.744,
  },
];

export const CITY_SUMMARIES: CitySummary[] = [
  {
    city: 'Bengaluru',
    state: 'Karnataka',
    defaultHubId: 'blr-indiranagar',
    areaLabel: 'Indiranagar, Bengaluru',
    heroTagline: 'Find your next favourite meal in Bengaluru.',
  },
  {
    city: 'Hyderabad',
    state: 'Telangana',
    defaultHubId: 'hyd-banjara',
    areaLabel: 'Banjara Hills, Hyderabad',
    heroTagline: 'Explore the best kitchens around Hyderabad.',
  },
  {
    city: 'Vijayawada',
    state: 'Andhra Pradesh',
    defaultHubId: 'vja-benz',
    areaLabel: 'Benz Circle, Vijayawada',
    heroTagline: 'Fresh local cravings delivered across Vijayawada.',
  },
  {
    city: 'Guntur',
    state: 'Andhra Pradesh',
    defaultHubId: 'gnt-brodipet',
    areaLabel: 'Brodipet, Guntur',
    heroTagline: 'Authentic spice and local favorites around Guntur.',
  },
  {
    city: 'Chennai',
    state: 'Tamil Nadu',
    defaultHubId: 'che-tnagar',
    areaLabel: 'T. Nagar, Chennai',
    heroTagline: 'Hot tiffins, filter coffee, and neighborhood kitchens in Chennai.',
  },
  {
    city: 'Mumbai',
    state: 'Maharashtra',
    defaultHubId: 'bom-bandra',
    areaLabel: 'Bandra West, Mumbai',
    heroTagline: 'Discover delicious food around Mumbai.',
  },
  {
    city: 'Delhi',
    state: 'Delhi',
    defaultHubId: 'del-cp',
    areaLabel: 'Connaught Place, Delhi',
    heroTagline: 'Curated tandoor, street chaat, and kitchens across Delhi.',
  },
  {
    city: 'Pune',
    state: 'Maharashtra',
    defaultHubId: 'pnq-kp',
    areaLabel: 'Koregaon Park, Pune',
    heroTagline: 'Handcrafted plates and local favorites delivered in Pune.',
  },
  {
    city: 'Kolkata',
    state: 'West Bengal',
    defaultHubId: 'ccu-parkstreet',
    areaLabel: 'Park Street, Kolkata',
    heroTagline: 'Explore beloved kitchens, rolls, and sweets in Kolkata.',
  },
  {
    city: 'Visakhapatnam',
    state: 'Andhra Pradesh',
    defaultHubId: 'vtz-rkbeach',
    areaLabel: 'RK Beach, Visakhapatnam',
    heroTagline: 'Coastal flavors and favorite neighborhood kitchens in Visakhapatnam.',
  },
  {
    city: 'Kochi',
    state: 'Kerala',
    defaultHubId: 'cok-fortkochi',
    areaLabel: 'Fort Kochi, Kochi',
    heroTagline: 'Malabar spice, coastal bakes, and fresh bowls in Kochi.',
  },
  {
    city: 'Jaipur',
    state: 'Rajasthan',
    defaultHubId: 'jai-cscheme',
    areaLabel: 'C-Scheme, Jaipur',
    heroTagline: 'Royal flavors, sweets, and local cafes around Jaipur.',
  },
];

const CITY_ALIASES: Record<string, string> = {
  bangalore: 'Bengaluru',
  bombay: 'Mumbai',
  madras: 'Chennai',
  calcutta: 'Kolkata',
  vizag: 'Visakhapatnam',
  vishakhapatnam: 'Visakhapatnam',
  cochin: 'Kochi',
  'new delhi': 'Delhi',
};

export function normalizeCityName(raw?: string | null): string {
  if (!raw) {
    return '';
  }
  const trimmed = raw.trim();
  if (!trimmed) {
    return '';
  }
  const lower = trimmed.toLowerCase();
  if (CITY_ALIASES[lower]) {
    return CITY_ALIASES[lower];
  }
  const summaryMatch = CITY_SUMMARIES.find((c) => c.city.toLowerCase() === lower);
  return summaryMatch ? summaryMatch.city : trimmed;
}

export function getCityHeroTagline(city?: string | null): string {
  const norm = normalizeCityName(city);
  const match = CITY_SUMMARIES.find((c) => c.city.toLowerCase() === norm.toLowerCase());
  return match?.heroTagline ?? `Discover delicious food around ${norm || 'your area'}.`;
}

export function findLocationByCity(city: string): DeliveryLocation | undefined {
  const norm = normalizeCityName(city);
  const summary = CITY_SUMMARIES.find((c) => c.city.toLowerCase() === norm.toLowerCase());
  if (!summary) {
    return undefined;
  }
  return LOCATION_HUBS.find((h) => h.id === summary.defaultHubId);
}

/**
 * Resolves free-form text or saved string (including legacy location strings or custom addresses)
 * into a structured DeliveryLocation object without inventing coordinates for unknown cities.
 */
export function resolveLocationFromInput(input: string): DeliveryLocation | null {
  const trimmed = input.trim();
  if (!trimmed) {
    return null;
  }
  const lower = trimmed.toLowerCase();

  // Exact hub locality match
  const exactHub = LOCATION_HUBS.find(
    (h) =>
      lower === h.label.toLowerCase() ||
      (lower.includes(h.locality.toLowerCase()) && lower.includes(h.city.toLowerCase())),
  );
  if (exactHub) {
    return exactHub;
  }

  // Known locality even without city typed (e.g. "Bandra West" or "Indiranagar")
  const localityMatch = LOCATION_HUBS.find((h) => lower.includes(h.locality.toLowerCase()));
  if (localityMatch) {
    return localityMatch;
  }

  // Known city or alias anywhere in input (keep user's custom street prefix if entered)
  for (const summary of CITY_SUMMARIES) {
    if (lower.includes(summary.city.toLowerCase())) {
      return {
        id: `custom-${summary.city.toLowerCase()}`,
        label: trimmed,
        locality: trimmed.split(',')[0]?.trim() || summary.city,
        city: summary.city,
        state: summary.state,
        country: 'India',
        isCustom: true,
      };
    }
  }
  for (const [alias, canonical] of Object.entries(CITY_ALIASES)) {
    if (lower.includes(alias)) {
      const summary = CITY_SUMMARIES.find((c) => c.city === canonical)!;
      return {
        id: `custom-${canonical.toLowerCase()}`,
        label: trimmed,
        locality: trimmed.split(',')[0]?.trim() || canonical,
        city: canonical,
        state: summary.state,
        country: 'India',
        isCustom: true,
      };
    }
  }

  // Unrecognized city/town — treat final comma segment as custom city without inventing coords/state
  const parts = trimmed
    .split(',')
    .map((p) => p.trim())
    .filter(Boolean);
  const derivedCity = parts.length >= 2 ? parts[parts.length - 1] : parts[0];
  const derivedLocality = parts[0] || derivedCity;
  return {
    id: `custom-${derivedCity.toLowerCase().replace(/\s+/g, '-')}`,
    label: trimmed,
    locality: derivedLocality,
    city: derivedCity,
    state: '',
    country: 'India',
    isCustom: true,
  };
}

export function getRestaurantLocationMatch(
  restaurant: { city?: string | null; address?: string | null },
  selected: DeliveryLocation,
): { matches: boolean; detectedCity: string | null } {
  const selectedCity = normalizeCityName(selected.city).toLowerCase();
  const dbCity = normalizeCityName(restaurant.city);
  if (dbCity) {
    return {
      matches: dbCity.toLowerCase() === selectedCity,
      detectedCity: dbCity,
    };
  }
  // Legacy record without normalized city cannot be assumed inside the selected city
  const addressLower = (restaurant.address ?? '').toLowerCase();
  const detectedFromSummary = CITY_SUMMARIES.find((c) =>
    addressLower.includes(c.city.toLowerCase()),
  );
  if (detectedFromSummary) {
    return {
      matches: detectedFromSummary.city.toLowerCase() === selectedCity,
      detectedCity: detectedFromSummary.city,
    };
  }
  return {
    matches: false,
    detectedCity: null,
  };
}
