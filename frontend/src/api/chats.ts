import { api } from "./http";
import type { Agent, Chat, Message, SkillResponse, SupervisorOverview } from "./types";

export const chatApi = {
  create(requiredSkill: string | null, priority: number | null): Promise<Chat> {
    return api<Chat>("/api/chats", {
      method: "POST",
      body: JSON.stringify({ requiredSkill, priority }),
    });
  },

  get(chatId: string): Promise<Chat> {
    return api<Chat>(`/api/chats/${chatId}`);
  },

  mine(): Promise<Chat[]> {
    return api<Chat[]>("/api/chats/mine");
  },

  accept(chatId: string): Promise<Chat> {
    return api<Chat>(`/api/chats/${chatId}/accept`, { method: "POST" });
  },

  close(chatId: string): Promise<Chat> {
    return api<Chat>(`/api/chats/${chatId}/close`, { method: "POST" });
  },

  messages(chatId: string): Promise<Message[]> {
    return api<Message[]>(`/api/chats/${chatId}/messages`);
  },
};

export const agentApi = {
  me(): Promise<Agent> {
    return api<Agent>("/api/agents/me");
  },
};

export const supervisorApi = {
  overview(): Promise<SupervisorOverview> {
    return api<SupervisorOverview>("/api/supervisor/overview");
  },
};

export const skillApi = {
  async list(): Promise<string[]> {
    const skills = await api<SkillResponse[]>("/api/skills");
    return skills.map((skill) => skill.name);
  },
};
