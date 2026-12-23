export interface ApiFieldError {
  field: string;
  message: string;
}

export interface ApiErrorResponse {
  status: string;
  message: string;
  timestamp: string;
  errors?: ApiFieldError[];
}

export interface UserProfile {
  id: number;
  username: string;
  name: string;
  systemRole: 'USER' | 'ADMIN';
}

export interface AuthResponse {
  token: string;
  refreshToken: string;
  expiresInSeconds: number;
  user: UserProfile;
}

export type ProjectRole = 'OWNER' | 'EDITOR' | 'VIEWER';

export interface ProjectSummary {
  id: number;
  name: string;
  projectName: string;
  isPublic: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface Project {
  id: number;
  name: string;
  isPublic: boolean;
  createdAt: string;
  updatedAt: string;
  owner: UserProfile;
}

export interface ProjectMember {
  userId: number;
  username: string;
  name: string;
  projectRole: ProjectRole;
  invitedAt: string;
  acceptedAt: string | null;
}

export interface FileNode {
  path: string;
  modifiedAt: string;
  size: number;
  type: string;
}

export interface FileContent {
  path: string;
  content: string;
  contentType: string;
  size: number;
}

export interface Plan {
  id: number;
  name: string;
  maxProjects: number;
  maxTokensPerDay: number;
  maxPreviews: number;
  unlimitedAi: boolean;
  price: string;
  priceCents: number;
  currency: string;
  billingInterval: 'FREE' | 'MONTH' | 'YEAR';
}

export interface Subscription {
  plan: Plan;
  status: 'ACTIVE' | 'TRIALING' | 'CANCELED' | 'PAST_DUE' | 'INCOMPLETE';
  periodEnd: string | null;
  cancelAtPeriodEnd: boolean;
  tokensUsedThisCycle: number;
}

export interface UsageToday {
  tokensUsed: number;
  tokensLimit: number;
  previewsRunning: number;
  previewsLimit: number;
}

export interface PlanLimits {
  planName: string;
  maxTokensPerDay: number;
  maxProjects: number;
  maxPreviews: number;
  unlimitedAi: boolean;
}

export interface ChatSession {
  id: number;
  projectId: number;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export type MessageRole = 'USER' | 'ASSISTANT' | 'SYSTEM' | 'TOOL';

export interface ChatMessage {
  id: number;
  role: MessageRole;
  content: string;
  toolCalls: Array<Record<string, unknown>> | null;
  tokensUsed: number;
  createdAt: string;
}

export interface ChatTurnResponse {
  userMessage: ChatMessage;
  assistantMessage: ChatMessage;
  updatedFiles: string[];
}

export type PreviewStatus = 'CREATING' | 'RUNNING' | 'FAILED' | 'TERMINATED';

export interface Preview {
  id: number;
  projectId: number;
  previewUrl: string;
  status: PreviewStatus;
  startedAt: string | null;
  terminatedAt: string | null;
  createdAt: string;
}
