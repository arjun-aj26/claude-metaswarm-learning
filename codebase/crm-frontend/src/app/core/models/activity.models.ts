export type ActivityType =
  | 'CALL' | 'EMAIL' | 'MEETING' | 'NOTE' | 'TASK'
  | 'DEMO' | 'SITE_VISIT' | 'LINKEDIN' | 'SMS' | 'OTHER';

export type RelatedEntityType = 'ACCOUNT' | 'CONTACT' | 'LEAD' | 'OPPORTUNITY';

export type TaskStatus  = 'OPEN' | 'IN_PROGRESS' | 'WAITING' | 'COMPLETED' | 'CANCELLED';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

export interface Activity {
  id:                string;
  activityType:      ActivityType;
  subject:           string;
  description?:      string;
  relatedEntityType?: RelatedEntityType;
  relatedEntityId?:  string;
  ownerUserId?:      string;
  activityDate?:     string;
  dueDate?:          string;
  completedAt?:      string;
  completed:         boolean;
  durationMinutes?:  number;
  location?:         string;
  callOutcome?:      string;
  aiSummary?:        string;
  aiSentiment?:      string;
  aiNextSteps?:      string;
  customFields?:     Record<string, unknown>;
  attachments?:      Attachment[];
  createdAt:         string;
  updatedAt:         string;
  createdBy?:        string;
  version?:          number;
}

export interface Attachment {
  id:             string;
  activityId:     string;
  fileName:       string;
  contentType:    string;
  fileSizeBytes:  number;
  downloadUrl?:   string;
  virusScanned:   boolean;
  virusFree:      boolean;
  createdAt:      string;
}

export interface ActivityRequest {
  activityType:       ActivityType;
  subject:            string;
  description?:       string;
  relatedEntityType?: RelatedEntityType;
  relatedEntityId?:   string;
  ownerUserId?:       string;
  activityDate?:      string;
  dueDate?:           string;
  durationMinutes?:   number;
  location?:          string;
  callOutcome?:       string;
  customFields?:      Record<string, unknown>;
}

export interface Task {
  id:                string;
  title:             string;
  description?:      string;
  status:            TaskStatus;
  priority:          TaskPriority;
  assignedToUserId?: string;
  ownerUserId?:      string;
  dueDate?:          string;
  completedAt?:      string;
  reminderAt?:       string;
  recurrenceRule?:   string;
  parentTaskId?:     string;
  relatedEntityType?: RelatedEntityType;
  relatedEntityId?:  string;
  createdAt:         string;
  updatedAt:         string;
  createdBy?:        string;
  version?:          number;
}

export interface TaskRequest {
  title:              string;
  description?:       string;
  status?:            TaskStatus;
  priority?:          TaskPriority;
  assignedToUserId?:  string;
  dueDate?:           string;
  reminderAt?:        string;
  recurrenceRule?:    string;
  parentTaskId?:      string;
  relatedEntityType?: RelatedEntityType;
  relatedEntityId?:   string;
}
