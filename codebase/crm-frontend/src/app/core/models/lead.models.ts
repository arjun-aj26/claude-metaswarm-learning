export type LeadStatus =
  | 'NEW' | 'CONTACTED' | 'WORKING' | 'QUALIFIED'
  | 'UNQUALIFIED' | 'CONVERTED' | 'RECYCLED';

export type LeadRating = 'HOT' | 'WARM' | 'COLD';

export interface Lead {
  id:                 string;
  firstName:          string;
  lastName:           string;
  fullName:           string;
  email?:             string;
  phone?:             string;
  companyName?:       string;
  title?:             string;
  status:             LeadStatus;
  leadSourceId?:      number;
  rating?:            LeadRating;
  industryId?:        number;
  score?:             number;
  scoreBreakdown?:    Record<string, number>;
  scoreUpdatedAt?:    string;
  ownerUserId?:       string;
  teamId?:            string;
  converted:          boolean;
  convertedAt?:       string;
  convertedAccountId?: string;
  convertedContactId?: string;
  annualRevenue?:     number;
  employeeCount?:     number;
  countryIso2?:       string;
  doNotCall:          boolean;
  doNotEmail:         boolean;
  lastContactedAt?:   string;
  nextFollowUpAt?:    string;
  description?:       string;
  tags?:              string[];
  customFields?:      Record<string, unknown>;
  createdAt:          string;
  updatedAt:          string;
  createdBy?:         string;
  version?:           number;
}

export interface LeadRequest {
  firstName:      string;
  lastName:       string;
  email?:         string;
  phone?:         string;
  companyName?:   string;
  title?:         string;
  status?:        LeadStatus;
  leadSourceId?:  number;
  rating?:        LeadRating;
  industryId?:    number;
  annualRevenue?: number;
  employeeCount?: number;
  countryIso2?:   string;
  ownerUserId?:   string;
  teamId?:        string;
  campaignId?:    string;
  utmSource?:     string;
  utmMedium?:     string;
  utmCampaign?:   string;
  doNotCall?:     boolean;
  doNotEmail?:    boolean;
  nextFollowUpAt?: string;
  description?:   string;
  tags?:          string[];
  customFields?:  Record<string, unknown>;
}

export interface LeadConvertRequest {
  action:              'CREATE_NEW_ACCOUNT' | 'USE_EXISTING_ACCOUNT';
  existingAccountId?:  string;
  newAccountName?:     string;
  createContact?:      boolean;
  newOwnerUserId?:     string;
}
