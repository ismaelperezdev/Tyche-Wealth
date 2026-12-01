import { verifyRegistration } from "../../features/auth/api/authApi";
import VerificationPage from "./VerificationPage";

export default function VerifyRegistrationPage() {
  return (
    <VerificationPage
      tokenStorageKey="tyche.auth.verify-registration-token"
      title="Verify your email"
      description="Confirm your email address to finish creating your account."
      successMessage="Your email address has been verified. You can now sign in."
      verify={verifyRegistration}
    />
  );
}
