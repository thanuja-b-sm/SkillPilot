import React from 'react';
import { ContinueJourneyBanner } from './home/ContinueJourneyBanner';
import { HeroSection } from './home/HeroSection';
import { HumanJourneySection } from './home/HumanJourneySection';
import { ProductStorySection } from './home/ProductStorySection';
import { RealLifeSection } from './home/RealLifeSection';
import { RoadmapStorySection } from './home/RoadmapStorySection';
import { FinalCtaSection } from './home/FinalCtaSection';

export const HomePage: React.FC = () => {
  const scrollToJourney = () => {
    const el = document.getElementById('how-it-works');
    if (el) {
      el.scrollIntoView({ behavior: 'smooth' });
    }
  };

  return (
    <div className="w-full min-h-screen flex flex-col">
      {/* 1. Logged-in Continuation Module (Compact banner shown only when authenticated) */}
      <ContinueJourneyBanner />

      {/* 2. Hero: Dark / Immersive with Career Constellation Visual */}
      <HeroSection onScrollToJourney={scrollToJourney} />

      {/* 3. Section 2: Human Career Journey: Light / Soft Background */}
      <HumanJourneySection />

      {/* 4. Section 3: Product Story: White Background with Dark Visual Stage */}
      <ProductStorySection />

      {/* 5. Section 4: Real-Life Planning: Soft Light Background */}
      <RealLifeSection />

      {/* 6. Section 5: Roadmap Story: Dark / Immersive Ascending Journey */}
      <RoadmapStorySection />

      {/* 7. Section 6: Final CTA: Deep Gradient / Dark Minimal High-Impact */}
      <FinalCtaSection />
    </div>
  );
};
