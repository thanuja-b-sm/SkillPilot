import React from 'react';
import { QuestionnairePage } from '../QuestionnairePage';

interface CareerAssessmentStepProps {
  onComplete: () => void;
  onBack: () => void;
}

/**
 * Step 5: Career Assessment
 * 
 * Reuses the authoritative QuestionnairePage component directly.
 * Zero duplicate questions or copied intelligence logic.
 */
export const CareerAssessmentStep: React.FC<CareerAssessmentStepProps> = ({
  onComplete,
  onBack
}) => {
  return (
    <QuestionnairePage
      isEmbeddedInDiscovery={true}
      onComplete={onComplete}
      onBackToPreviousStep={onBack}
    />
  );
};
