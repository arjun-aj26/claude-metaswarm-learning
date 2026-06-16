export type ForecastCategory =
  | 'PIPELINE' | 'BEST_CASE' | 'COMMIT' | 'CLOSED_WON' | 'CLOSED_LOST' | 'OMITTED';

export type StageType = 'OPEN' | 'WON' | 'LOST';

export interface PipelineStage {
  id:           string;
  pipelineId:   string;
  name:         string;
  description?: string;
  displayOrder: number;
  probability:  number;
  stageType:    StageType;
  createdAt:    string;
  updatedAt:    string;
  version?:     number;
}

export interface Pipeline {
  id:          string;
  name:        string;
  description?: string;
  isDefault:   boolean;
  isActive:    boolean;
  stages:      PipelineStage[];
  createdAt:   string;
  updatedAt:   string;
  version?:    number;
}

export interface Opportunity {
  id:               string;
  name:             string;
  accountId:        string;
  pipelineId:       string;
  pipelineName:     string;
  stageId:          string;
  stageName:        string;
  stageProbability: number;
  amount?:          number;
  weightedAmount?:  number;
  currencyCode?:    string;
  closeDate?:       string;
  forecastCategory: ForecastCategory;
  description?:     string;
  ownerUserId?:     string;
  teamId?:          string;
  sourceLeadId?:    string;
  competitorNames?: string[];
  customFields?:    Record<string, unknown>;
  lineItems?:       LineItem[];
  createdAt:        string;
  updatedAt:        string;
  createdBy?:       string;
  version?:         number;
}

export interface LineItem {
  id:            string;
  opportunityId: string;
  productName:   string;
  description?:  string;
  quantity:      number;
  unitPrice:     number;
  discountPct?:  number;
  totalPrice:    number;
}

export interface OpportunityRequest {
  name:             string;
  accountId:        string;
  pipelineId:       string;
  stageId:          string;
  amount?:          number;
  currencyCode?:    string;
  closeDate?:       string;
  forecastCategory?: ForecastCategory;
  description?:     string;
  ownerUserId?:     string;
  sourceLeadId?:    string;
  competitorNames?: string[];
  customFields?:    Record<string, unknown>;
}
