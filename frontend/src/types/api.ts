export type Role = 'EMPLOYEE' | 'SUPPORT_AGENT' | 'ADMIN' | 'MANAGEMENT';

export type IncidentStatus = 'NEW' | 'ASSIGNED' | 'IN_PROGRESS' | 'ESCALATED' | 'RESOLVED' | 'CLOSED';
export type IncidentPriority = 'P1' | 'P2' | 'P3' | 'P4';
export type IncidentSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface UserSummary {
  id: string;
  email: string;
  fullName: string;
  role: Role;
  active: boolean;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Incident {
  id: string;
  referenceCode: string;
  title: string;
  description: string;
  affectedService: string | null;
  category: string | null;
  impactDetails: string | null;
  status: IncidentStatus;
  priority: IncidentPriority;
  severity: IncidentSeverity;
  reporterId: string;
  reporterName: string;
  assignedAgentId: string | null;
  assignedAgentName: string | null;
  assignedTeamId: string | null;
  assignedTeamName: string | null;
  resolutionNotes: string | null;
  resolutionApprovalStatus: string | null;
  resolutionReviewedAt: string | null;
  resolutionReviewNotes: string | null;
  resolvedAt: string | null;
  closedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface IncidentComment {
  id: string;
  incidentId: string;
  authorId: string;
  authorName: string;
  body: string;
  internal: boolean;
  createdAt: string;
}

export interface AuditLog {
  id: string;
  actorId: string | null;
  actorEmail: string | null;
  entityType: string;
  entityId: string;
  action: string;
  details: Record<string, unknown> | null;
  createdAt: string;
}

export interface SlaPolicy {
  id: string;
  priority: IncidentPriority;
  responseMinutes: number;
  resolutionMinutes: number;
}

export interface IncidentSla {
  id: string;
  incidentId: string;
  priority: IncidentPriority;
  responseDueAt: string;
  resolutionDueAt: string;
  firstRespondedAt: string | null;
  resolvedAt: string | null;
  status: 'ON_TRACK' | 'AT_RISK' | 'BREACHED' | 'MET';
  escalated: boolean;
  escalatedAt: string | null;
}

export interface AppNotification {
  id: string;
  incidentId: string | null;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface AiSuggestion {
  id: string;
  incidentId: string;
  suggestionType: 'CLASSIFICATION' | 'RESOLUTION_ASSIST';
  modelName: string;
  payload: Record<string, unknown>;
  status: 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'FALLBACK';
  latencyMs: number | null;
  reviewedById: string | null;
  reviewedAt: string | null;
  helpful: boolean | null;
  createdAt: string;
}

export interface SimilarIncident {
  incidentId: string;
  referenceCode: string;
  title: string;
  status: string;
  priority: string;
  similarityScore: number;
  matchReason: string;
}

export interface SimilarSearchResponse {
  query: string;
  aiAvailable: boolean;
  message: string;
  results: SimilarIncident[];
}

export interface KnowledgeSource {
  id: string;
  title: string;
  sourceType: 'MARKDOWN' | 'TEXT' | 'PDF' | 'RESOLVED_INCIDENT';
  fileName: string | null;
  ingestionStatus: 'PENDING' | 'INDEXED' | 'FAILED';
  errorMessage: string | null;
  chunkCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface RagCitation {
  sourceId: string;
  title: string;
  type: string;
  snippet: string;
  similarityScore: number;
}

export interface ResolutionAssistResponse {
  suggestionId: string;
  incidentId: string;
  aiAvailable: boolean;
  insufficientContext: boolean;
  message: string;
  modelName: string;
  probableCauses: { cause: string; likelihood: string; evidenceSourceIds: string[] }[];
  recommendedSteps: { step: string; sourceIds: string[] }[];
  verificationChecks: string[];
  riskNotes: string[];
  citations: RagCitation[];
}

export interface AiHealth {
  ollamaAvailable: boolean;
  baseUrl: string;
  chatModel: string;
  message: string;
}

export interface TeamDto {
  id: string;
  name: string;
  description: string | null;
}
