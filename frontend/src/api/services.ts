import { apiClient } from './client';
import type {
  AuthResponse,
  ChatMessage,
  ChatSession,
  ChatTurnResponse,
  FileContent,
  FileNode,
  Plan,
  PlanLimits,
  Preview,
  Project,
  ProjectMember,
  ProjectRole,
  ProjectSummary,
  Subscription,
  UsageToday,
  UserProfile,
} from '../types/api';

function encodeFilePath(path: string): string {
  return path
    .replace(/^\/+/, '')
    .split('/')
    .map((segment) => encodeURIComponent(segment))
    .join('/');
}

export const authApi = {
  signup: async (payload: { username: string; name: string; password: string }) => {
    const { data } = await apiClient.post<AuthResponse>('/api/auth/signup', payload);
    return data;
  },
  login: async (payload: { username: string; password: string }) => {
    const { data } = await apiClient.post<AuthResponse>('/api/auth/login', payload);
    return data;
  },
  logout: async (refreshToken: string | null) => {
    await apiClient.post('/api/auth/logout', refreshToken ? { refreshToken } : {});
  },
  me: async () => {
    const { data } = await apiClient.get<UserProfile>('/api/auth/me');
    return data;
  },
};

export const projectsApi = {
  list: async () => {
    const { data } = await apiClient.get<ProjectSummary[]>('/api/projects');
    return data;
  },
  getById: async (id: number) => {
    const { data } = await apiClient.get<Project>(`/api/projects/${id}`);
    return data;
  },
  create: async (payload: { name: string; isPublic?: boolean }) => {
    const { data } = await apiClient.post<Project>('/api/projects', payload);
    return data;
  },
  update: async (id: number, payload: { name: string; isPublic?: boolean }) => {
    const { data } = await apiClient.patch<Project>(`/api/projects/${id}`, payload);
    return data;
  },
  remove: async (id: number) => {
    await apiClient.delete(`/api/projects/${id}`);
  },
};

export const membersApi = {
  list: async (projectId: number) => {
    const { data } = await apiClient.get<ProjectMember[]>(`/api/projects/${projectId}/members`);
    return data;
  },
  invite: async (projectId: number, payload: { username: string; role: Exclude<ProjectRole, 'OWNER'> }) => {
    const { data } = await apiClient.post<ProjectMember>(`/api/projects/${projectId}/members`, payload);
    return data;
  },
  updateRole: async (projectId: number, memberId: number, role: Exclude<ProjectRole, 'OWNER'>) => {
    const { data } = await apiClient.patch<ProjectMember>(`/api/projects/${projectId}/members/${memberId}`, { role });
    return data;
  },
  remove: async (projectId: number, memberId: number) => {
    await apiClient.delete(`/api/projects/${projectId}/members/${memberId}`);
  },
};

export const filesApi = {
  list: async (projectId: number) => {
    const { data } = await apiClient.get<FileNode[]>(`/api/projects/${projectId}/files`);
    return data;
  },
  read: async (projectId: number, path: string) => {
    const { data } = await apiClient.get<FileContent>(`/api/projects/${projectId}/files/${encodeFilePath(path)}`);
    return data;
  },
  write: async (projectId: number, path: string, content: string, contentType?: string) => {
    const { data } = await apiClient.put<FileContent>(
      `/api/projects/${projectId}/files/${encodeFilePath(path)}`,
      { content, contentType }
    );
    return data;
  },
  remove: async (projectId: number, path: string) => {
    await apiClient.delete(`/api/projects/${projectId}/files/${encodeFilePath(path)}`);
  },
};

export const chatApi = {
  listSessions: async (projectId: number) => {
    const { data } = await apiClient.get<ChatSession[]>(`/api/projects/${projectId}/chats`);
    return data;
  },
  createSession: async (projectId: number, title: string) => {
    const { data } = await apiClient.post<ChatSession>(`/api/projects/${projectId}/chats`, { title });
    return data;
  },
  listMessages: async (projectId: number, sessionId: number) => {
    const { data } = await apiClient.get<ChatMessage[]>(`/api/projects/${projectId}/chats/${sessionId}/messages`);
    return data;
  },
  sendMessage: async (projectId: number, sessionId: number, content: string) => {
    const { data } = await apiClient.post<ChatTurnResponse>(
      `/api/projects/${projectId}/chats/${sessionId}/messages`,
      { content }
    );
    return data;
  },
};

export const previewApi = {
  list: async (projectId: number) => {
    const { data } = await apiClient.get<Preview[]>(`/api/projects/${projectId}/previews`);
    return data;
  },
  start: async (projectId: number) => {
    const { data } = await apiClient.post<Preview>(`/api/projects/${projectId}/previews`);
    return data;
  },
  stop: async (projectId: number, previewId: number) => {
    await apiClient.delete(`/api/projects/${projectId}/previews/${previewId}`);
  },
};

export const billingApi = {
  plans: async () => {
    const { data } = await apiClient.get<Plan[]>('/api/plans');
    return data;
  },
  subscription: async () => {
    const { data } = await apiClient.get<Subscription>('/api/me/subscription');
    return data;
  },
  checkout: async (planId: number) => {
    const { data } = await apiClient.post<{ checkoutUrl: string }>('/api/stripe/checkout', { planId });
    return data;
  },
  portal: async () => {
    const { data } = await apiClient.post<{ portalUrl: string }>('/api/stripe/portal');
    return data;
  },
};

export const usageApi = {
  today: async () => {
    const { data } = await apiClient.get<UsageToday>('/api/usage/today');
    return data;
  },
  limits: async () => {
    const { data } = await apiClient.get<PlanLimits>('/api/usage/limits');
    return data;
  },
};
