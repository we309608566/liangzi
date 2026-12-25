export type QueueTaskStatus = "queued" | "running" | "paused" | "completed" | "failed" | "stopped";
export type QueueTask = {
  id: string; name: string; mode: "encrypt" | "decrypt"; progress: number; status: QueueTaskStatus;
  source: string; target: string; outputUri?: string; size: string; error?: string; batchId?: string;
  batchIndex?: number; batchTotal?: number;
};
export type QueueSnapshot = { paused: boolean; stopped: boolean; tasks: QueueTask[] };
export function createQueueTasks(items: Array<Pick<QueueTask, "name" | "source" | "target" | "size">>, mode: QueueTask["mode"]): QueueTask[] {
  const batchId = `${mode}-batch-${Date.now()}`;
  return items.map((item, index) => ({ ...item, id: `${batchId}-${index}`, mode, progress: 0, status: "queued", batchId, batchIndex: index + 1, batchTotal: items.length }));
}
/** State transition helper only; actual progress must come from native onTransformProgress events. */
export function updateQueueTick(snapshot: QueueSnapshot, _concurrency: number): QueueSnapshot {
  if (!snapshot.paused && !snapshot.stopped) return snapshot;
  return {
    ...snapshot,
    tasks: snapshot.tasks.map((task) => task.status === "running" ? { ...task, status: snapshot.stopped ? "stopped" : "paused" } : task),
  };
}
