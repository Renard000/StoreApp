import path from 'path';
import { fileURLToPath } from 'url';
import webpack from 'webpack';
import MiniCssExtractPlugin from 'mini-css-extract-plugin';
import HtmlWebpackPlugin from 'html-webpack-plugin';
import CopyPlugin from 'copy-webpack-plugin';
import dotenv from 'dotenv';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

// Liste blanche des variables accessibles dans le navigateur.
// Ne jamais y mettre un secret : tout ce qui est ici est lisible par n'importe quel visiteur.
const PUBLIC_VARS = ['API_BASE_URL'];

export default (env = {}, argv = {}) => {
  const mode = argv.mode || env.mode || 'development';
  const isProduction = mode === 'production';

  // Charger d'abord le fichier correspondant au mode,
  // puis .env sans écraser les variables déjà définies.
  dotenv.config({ path: path.resolve(__dirname, `.env.${mode}`), quiet: true });
  dotenv.config({ path: path.resolve(__dirname, '.env'), quiet: true });

  const definitions = Object.fromEntries(
    PUBLIC_VARS.map((name) => [`process.env.${name}`, JSON.stringify(process.env[name] ?? '')]),
  );

  const plugins = [
    new HtmlWebpackPlugin({ template: './src/index.html' }),
    new webpack.DefinePlugin(definitions),
    // Copie les fichiers publics sans écraser index.html généré par HtmlWebpackPlugin.
    new CopyPlugin({
      patterns: [
        { from: 'public', to: '.', noErrorOnMissing: true, globOptions: { ignore: ['**/index.html'] } },
      ],
    }),
  ];

  // Extraire le CSS en production plutôt que de l'injecter dans la page avec style-loader.
  if (isProduction) {
    plugins.push(new MiniCssExtractPlugin({
      filename: 'styles.[contenthash].css',
      chunkFilename: 'chunks/styles.[contenthash].css',
    }));
  }

  return {
    mode,
    entry: './src/Main.jsx',

    // Cartes de source rapides en développement ; aucune en production (fichiers plus légers).
    devtool: isProduction ? false : 'eval-cheap-module-source-map',

    output: {
      path: path.resolve(__dirname, './dist'),
      filename: 'bundle.[contenthash].js',
      chunkFilename: 'chunks/[name].[contenthash].js',
      clean: true,
      publicPath: '/',
    },

    plugins,

    resolve: { extensions: ['.jsx', '.js'] },

    module: {
      rules: [
        {
          test: /\.jsx?$/,
          exclude: /node_modules/,
          use: {
            loader: 'babel-loader',
            options: {
              cacheDirectory: true, // recompilations beaucoup plus rapides
              presets: [
                '@babel/preset-env',
                // runtime automatique : plus besoin d'écrire « import React » dans chaque fichier.
                // Sans `development`, Babel suit NODE_ENV : en production, jsxDEV n'existe pas.
                ['@babel/preset-react', { runtime: 'automatic', development: !isProduction }],
              ],
            },
          },
        },
        {
          test: /\.css$/i,
          use: [isProduction ? MiniCssExtractPlugin.loader : 'style-loader', 'css-loader'],
        },
        {
          test: /\.(jpe?g|png|gif|svg|pdf)$/i,
          type: 'asset/resource',
          generator: { filename: 'assets/[name].[contenthash][ext]' },
        },
        {
          test: /\.(woff2?|ttf|eot)$/i,
          type: 'asset/resource',
          generator: { filename: 'fonts/[name].[contenthash][ext]' },
        },
      ],
    },

    optimization: {
      // Sépare le runtime de Webpack pour favoriser le cache.
      runtimeChunk: 'single',
      // Partage les dépendances entre les bundles.
      splitChunks: { chunks: 'all' },
    },

    performance: { hints: isProduction ? 'warning' : false },

    devServer: {
      static: { directory: path.join(__dirname, 'public') },
      historyApiFallback: true,
      compress: true,
      port: 9000,
      host: '127.0.0.1',
      // /api et /uploads sont relayés vers le backend : même origine pour le navigateur, donc pas de CORS,
      // et les chemins d'images /uploads/… s'affichent tels quels.
      proxy: [{ context: ['/api', '/uploads'], target: 'http://127.0.0.1:3000' }],
    },
  };
};
