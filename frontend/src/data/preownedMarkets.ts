export type Merchant = {
  code: string;
  name: string;
  merchantId: number;
  externalId: number;
  countries: string[];
};

export type CountryStore = {
  storeId: number;
  iso: string;
  country: string;
  merchantCode: Merchant["code"];
};

export const merchants: Merchant[] = [
  {
    code: "GB",
    name: "ZARA UK",
    merchantId: 600,
    externalId: 10706,
    countries: ["GB"],
  },
  {
    code: "EK",
    name: "ZARA EK",
    merchantId: 700,
    externalId: 10701,
    countries: [
      "ES",
      "PT",
      "FR",
      "DE",
      "BE",
      "NL",
      "LU",
      "AT",
      "IT",
      "FI",
      "IE",
      "GR",
      "HR",
      "SK",
      "SI",
    ],
  },
  {
    code: "US",
    name: "ZARA US",
    merchantId: 853,
    externalId: 11719,
    countries: ["US"],
  },
];

export const countryStores: CountryStore[] = [
  { storeId: 10701, iso: "ES", country: "España", merchantCode: "EK" },
  { storeId: 10702, iso: "PT", country: "Portugal", merchantCode: "EK" },
  { storeId: 10703, iso: "FR", country: "Francia", merchantCode: "EK" },
  { storeId: 10704, iso: "IT", country: "Italia", merchantCode: "EK" },
  { storeId: 10705, iso: "DE", country: "Alemania", merchantCode: "EK" },
  { storeId: 10706, iso: "GB", country: "Reino Unido", merchantCode: "GB" },
  { storeId: 11702, iso: "AT", country: "Austria", merchantCode: "EK" },
  { storeId: 11703, iso: "BE", country: "Bélgica", merchantCode: "EK" },
  { storeId: 11705, iso: "SK", country: "Eslovaquia", merchantCode: "EK" },
  { storeId: 11706, iso: "SI", country: "Eslovenia", merchantCode: "EK" },
  { storeId: 11707, iso: "FI", country: "Finlandia", merchantCode: "EK" },
  { storeId: 11708, iso: "GR", country: "Grecia", merchantCode: "EK" },
  { storeId: 11709, iso: "NL", country: "Países Bajos", merchantCode: "EK" },
  { storeId: 11710, iso: "IE", country: "Irlanda", merchantCode: "EK" },
  { storeId: 11711, iso: "LU", country: "Luxemburgo", merchantCode: "EK" },
  { storeId: 11719, iso: "US", country: "Estados Unidos", merchantCode: "US" },
  { storeId: 11737, iso: "HR", country: "Croacia", merchantCode: "EK" },
];
