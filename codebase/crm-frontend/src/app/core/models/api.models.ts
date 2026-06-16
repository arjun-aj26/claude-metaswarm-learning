export interface ApiResponse<T> {
  status: 'success' | 'error';
  data:   T;
  meta:   ApiMeta;
}

export interface ApiMeta {
  requestId:    string;
  timestamp:    string;
  apiVersion:   string;
  tenantId:     string;
  processingMs: number;
  pagination?:  PageInfo;
}

export interface PageInfo {
  page:          number;
  pageSize:      number;
  totalPages:    number;
  totalElements: number;
  hasNext:       boolean;
  hasPrevious:   boolean;
}

export interface ErrorResponse {
  status: 'error';
  error: {
    code:       string;
    message:    string;
    timestamp:  string;
    traceId?:   string;
    violations?: Violation[];
  };
}

export interface Violation {
  field:   string;
  code:    string;
  message: string;
}

export interface PageRequest {
  page?:    number;
  pageSize?: number;
  sortBy?:  string;
  sortDir?: 'ASC' | 'DESC';
}
