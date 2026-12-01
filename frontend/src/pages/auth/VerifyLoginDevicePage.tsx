import { verifyLoginDevice } from "../../features/auth/api/authApi";
import VerificationPage from "./VerificationPage";

export default function VerifyLoginDevicePage() {
  return (
    <VerificationPage
      tokenStorageKey="tyche.auth.verify-login-device-token"
      title="Confirm this device"
      description="Confirm that you recognize this device before signing in."
      successMessage="This device is confirmed. Return to sign in to continue."
      verify={verifyLoginDevice}
    />
  );
}
