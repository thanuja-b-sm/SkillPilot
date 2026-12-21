import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../context/AppContext';
import { roadmapApi } from '../../api';
import { CareerRoadmap, RoadmapTask } from '../../types';

export function useRoadmap() {
  const { userRole, token, showToast } = useApp();
  const [roadmap, setRoadmap] = useState<CareerRoadmap | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isOperating, setIsOperating] = useState<boolean>(false);
  const [isGenerating, setIsGenerating] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);

  const fetchRoadmap = useCallback(async () => {
    if (userRole === 'guest' || !token) {
      setRoadmap(null);
      setIsLoading(false);
      return;
    }

    setIsLoading(true);
    setError(null);
    try {
      const data = await roadmapApi.get();
      setRoadmap(data);
    } catch (err) {
      // 404 or missing roadmap means no roadmap generated yet
      setRoadmap(null);
    } finally {
      setIsLoading(false);
    }
  }, [userRole, token]);

  useEffect(() => {
    fetchRoadmap();
  }, [fetchRoadmap]);

  const generateRoadmap = useCallback(async (durationMonths: number, weeklyHours: number): Promise<CareerRoadmap> => {
    setIsGenerating(true);
    setError(null);
    try {
      const generated = await roadmapApi.generate(durationMonths, weeklyHours);
      setRoadmap(generated);
      showToast(`${durationMonths}-month roadmap generated successfully!`, 'success');
      return generated;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to generate roadmap';
      setError(msg);
      showToast(msg, 'error');
      throw err;
    } finally {
      setIsGenerating(false);
    }
  }, [showToast]);

  const completeTask = useCallback(async (task: RoadmapTask): Promise<void> => {
    if (!roadmap || isOperating) return;
    const nextCompleted = task.status !== 'COMPLETED';
    setIsOperating(true);
    try {
      const updated = await roadmapApi.completeTask(task.id, nextCompleted);
      setRoadmap(updated);
      showToast(
        nextCompleted
          ? `Completed "${task.title}"!`
          : `Reopened "${task.title}".`,
        'success'
      );
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to update task status';
      showToast(msg, 'error');
      throw err;
    } finally {
      setIsOperating(false);
    }
  }, [roadmap, isOperating, showToast]);

  const moveTask = useCallback(async (taskId: string, targetWeek: number): Promise<void> => {
    if (!roadmap || isOperating) return;
    setIsOperating(true);
    try {
      const updated = await roadmapApi.moveTask(taskId, targetWeek);
      setRoadmap(updated);
      showToast(`Task rescheduled to Week ${targetWeek}.`, 'success');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to reschedule task';
      showToast(msg, 'error');
      throw err;
    } finally {
      setIsOperating(false);
    }
  }, [roadmap, isOperating, showToast]);

  const addNoteToTask = useCallback(async (taskId: string, note: string): Promise<void> => {
    if (!roadmap || isOperating) return;
    setIsOperating(true);
    try {
      const updated = await roadmapApi.addNoteToTask(taskId, note);
      setRoadmap(updated);
      showToast('Learning note saved.', 'success');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to save note';
      showToast(msg, 'error');
      throw err;
    } finally {
      setIsOperating(false);
    }
  }, [roadmap, isOperating, showToast]);

  return {
    roadmap,
    isLoading,
    isOperating,
    isGenerating,
    error,
    refetch: fetchRoadmap,
    generateRoadmap,
    completeTask,
    moveTask,
    addNoteToTask
  };
}
