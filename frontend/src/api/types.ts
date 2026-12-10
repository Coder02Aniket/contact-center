/** Wire shapes. These mirror the Spring records one-to-one; do not invent fields. */

export type Role = "CUSTOMER" | "AGENT" | "SUPERVISOR";
export type ChatStatus = "WAITING" | "ASSIGNED" | "ACTIVE" | "CLOSED";
export type AgentStatus = "AVAILABLE" | "BUSY" | "OFFLINE";

export interface User {
  id: string;
  email: string;
  displayName: string;
  role: Role;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface Chat {
  id: string;
  customerId: string;
  queueId: string | null;
  requiredSkill: string | null;
  priority: number;
  status: ChatStatus;
  assignedAgentId: string | null;
  createdAt: string;
  assignedAt: string | null;
  acceptDeadline: string | null;
  acceptedAt: string | null;
  closedAt: string | null;
}

export interface Agent {
  id: string;
  userId: string;
  email: string | null;
  displayName: string | null;
  status: AgentStatus;
  capacity: number;
  skills: string[];
}

export interface Message {
  id: string;
  chatId: string;
  senderId: string;
  body: string;
  createdAt: string;
}

/** `/topic/chat/{id}` carries two shapes; `body` means a message, `status` a state change. */
export type ChatTopicEvent = Message | ChatStatusEvent;

export interface ChatStatusEvent {
  chatId: string;
  status: ChatStatus;
  reason: string | null;
}

export interface Assignment {
  chatId: string;
  customerId: string;
  assignedAt: string;
  acceptDeadline: string;
}

export interface SkillResponse {
  name: string;
}

export interface StompError {
  code: string;
  message: string;
  destination: string;
}

export type TranscriptEntry =
  | { kind: "message"; id: string; senderId: string; body: string; createdAt: string }
  | { kind: "system"; id: string; text: string };

export interface FieldViolation {
  field: string;
  message: string;
}

export interface ApiErrorBody {
  status: number;
  code: string;
  message: string;
  path?: string;
  fieldErrors?: FieldViolation[];
}

export interface WaitingChatView {
  chatId: string;
  requiredSkill: string | null;
  priority: number;
  waitSeconds: number;
}

export interface AgentView {
  agentId: string;
  userId: string;
  displayName: string;
  email: string;
  status: AgentStatus;
  capacity: number;
  activeChats: number;
  skills: string[];
}

export interface SupervisorOverview {
  generatedAt: string;
  queueDepth: number;
  oldestWaitSeconds: number;
  availableAgents: number;
  busyAgents: number;
  offlineAgents: number;
  waiting: WaitingChatView[];
  agents: AgentView[];
}

export function isChatStatusEvent(event: ChatTopicEvent): event is ChatStatusEvent {
  return "status" in event;
}
