export type AccountType =
  | 'PROSPECT' | 'CUSTOMER' | 'PARTNER' | 'VENDOR' | 'COMPETITOR' | 'OTHER';

export interface Account {
  id:              string;
  accountNumber?:  string;
  name:            string;
  accountType?:    AccountType;
  industryId?:     number;
  website?:        string;
  phone?:          string;
  employeeCount?:  number;
  annualRevenue?:  number;
  currencyCode?:   string;
  countryIso2?:    string;
  billingCity?:    string;
  billingState?:   string;
  billingCountry?: string;
  shippingCity?:   string;
  parentAccountId?: string;
  ownerUserId?:    string;
  teamId?:         string;
  slaTier?:        string;
  healthScore?:    number;
  tags?:           string[];
  customFields?:   Record<string, unknown>;
  description?:    string;
  createdAt:       string;
  updatedAt:       string;
  createdBy?:      string;
  version?:        number;
}

export interface AccountRequest {
  name:            string;
  accountType?:    AccountType;
  industryId?:     number;
  website?:        string;
  phone?:          string;
  employeeCount?:  number;
  annualRevenue?:  number;
  currencyCode?:   string;
  countryIso2?:    string;
  billingStreet?:  string;
  billingCity?:    string;
  billingState?:   string;
  billingZip?:     string;
  billingCountry?: string;
  parentAccountId?: string;
  ownerUserId?:    string;
  teamId?:         string;
  slaTier?:        string;
  tags?:           string[];
  customFields?:   Record<string, unknown>;
  description?:    string;
}

export interface Contact {
  id:             string;
  accountId?:     string;
  firstName:      string;
  lastName:       string;
  fullName:       string;
  email?:         string;
  phoneMobile?:   string;
  phoneWork?:     string;
  title?:         string;
  department?:    string;
  linkedinUrl?:   string;
  mailingCity?:   string;
  mailingCountry?: string;
  ownerUserId?:   string;
  leadSource?:    string;
  doNotContact:   boolean;
  preferredChannel?: string;
  timezoneId?:    number;
  tags?:          string[];
  customFields?:  Record<string, unknown>;
  createdAt:      string;
  updatedAt:      string;
  version?:       number;
}

export interface ContactRequest {
  accountId?:     string;
  firstName:      string;
  lastName:       string;
  email?:         string;
  phoneMobile?:   string;
  phoneWork?:     string;
  title?:         string;
  department?:    string;
  linkedinUrl?:   string;
  mailingStreet?: string;
  mailingCity?:   string;
  mailingState?:  string;
  mailingZip?:    string;
  mailingCountry?: string;
  ownerUserId?:   string;
  leadSource?:    string;
  doNotContact?:  boolean;
  preferredChannel?: string;
  timezoneId?:    number;
  tags?:          string[];
  customFields?:  Record<string, unknown>;
}
