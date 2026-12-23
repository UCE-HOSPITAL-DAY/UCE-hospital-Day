import HeroSection from '../components/landing/HeroSection'
import KeyFacts from '../components/landing/KeyFacts'
import { BookingStepsSection, CareUnitsSection } from '../components/landing/LandingSections'
import QuickAccessBar from '../components/landing/QuickAccessBar'

export default function HomePage() {
  return (
    <>
      <HeroSection />
      <QuickAccessBar />
      <CareUnitsSection />
      <KeyFacts />
      <BookingStepsSection />
    </>
  )
}
