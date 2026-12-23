/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  // The service-role client must never be bundled for the browser. This is a
  // second line of defence on top of the `server-only` imports.
  experimental: {
    serverActions: {
      bodySizeLimit: "4mb",
    },
  },
};

export default nextConfig;
