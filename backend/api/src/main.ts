import { INestApplication, ValidationPipe, VersioningType } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { NestFactory } from '@nestjs/core';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import { AppModule } from './app.module';
import { GlobalHttpExceptionFilter } from './common/filters/global-exception.filter';
import { RequestLoggingInterceptor } from './common/logging/request-logging.interceptor';
import { StructuredLogger } from './common/logging/structured-logger.service';
import { NodeEnvironment } from './config/env.validation';

export function configureApp(app: INestApplication): void {
  const logger = app.get(StructuredLogger);

  app.setGlobalPrefix('api');
  app.enableVersioning({
    type: VersioningType.URI,
    defaultVersion: '1',
  });

  app.useGlobalPipes(
    new ValidationPipe({
      whitelist: true,
      forbidNonWhitelisted: true,
      transform: true,
    }),
  );

  app.useGlobalFilters(new GlobalHttpExceptionFilter(logger));
  app.useGlobalInterceptors(new RequestLoggingInterceptor(logger));
}

async function bootstrap(): Promise<void> {
  const app = await NestFactory.create(AppModule, { bufferLogs: true });
  const logger = app.get(StructuredLogger);
  app.useLogger(logger);

  configureApp(app);

  const configService = app.get(ConfigService);
  const nodeEnv = configService.get<NodeEnvironment>('NODE_ENV', NodeEnvironment.Development);
  app.enableShutdownHooks();

  const corsOrigin = configService.get<string>('CORS_ORIGIN');
  if (corsOrigin) {
    app.enableCors({
      origin: corsOrigin.split(',').map((item) => item.trim()).filter(Boolean),
      credentials: true,
    });
  }

  const swaggerEnabled =
    configService.get<boolean>('SWAGGER_ENABLED') ?? nodeEnv !== NodeEnvironment.Production;

  if (swaggerEnabled) {
    const swaggerConfig = new DocumentBuilder()
      .setTitle('KOMS API')
      .setDescription('Karate Organisation Management System REST API')
      .setVersion('1.0')
      .addBearerAuth()
      .build();

    const document = SwaggerModule.createDocument(app, swaggerConfig);
    SwaggerModule.setup('api/docs', app, document);
  }

  const port = configService.get<number>('PORT', 3000);
  await app.listen(port, '0.0.0.0');
  logger.log(`KOMS API listening on 0.0.0.0:${port} (${nodeEnv})`, 'Bootstrap');
}

if (require.main === module) {
  void bootstrap();
}
